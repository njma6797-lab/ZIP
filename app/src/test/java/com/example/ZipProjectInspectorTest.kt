package com.example

import com.example.data.zip.ZipProjectInspector
import com.example.domain.model.ProjectType
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ZipProjectInspectorTest {

  private fun createZipBytes(entries: Map<String, String>): ByteArray {
    val baos = ByteArrayOutputStream()
    ZipOutputStream(baos).use { zos ->
      entries.forEach { (name, content) ->
        zos.putNextEntry(ZipEntry(name))
        zos.write(content.toByteArray(StandardCharsets.UTF_8))
        zos.closeEntry()
      }
    }
    return baos.toByteArray()
  }

  @Test
  fun detectsExpoProject_andExtractsMetadata() {
    val bytes =
      createZipBytes(
        mapOf(
          "my-expo-app/package.json" to
            """{"name":"negm-demo","version":"2.1.0","dependencies":{"expo":"~52.0.0","react":"18.3.1"}}""",
          "my-expo-app/app.json" to
            """{"expo":{"name":"NEGM Demo","version":"2.1.0","android":{"package":"com.negm.demo","versionCode":7}}}""",
          "my-expo-app/eas.json" to """{"build":{"preview":{"android":{"buildType":"apk"}}}}""",
        )
      )

    val result =
      ZipProjectInspector.inspect(ByteArrayInputStream(bytes), "negm-demo.zip", bytes.size.toLong())

    assertTrue(result.isSafe)
    assertTrue(result.isReadyToBuild)
    assertEquals(ProjectType.EXPO, result.projectType)
    assertEquals("NEGM Demo", result.appName)
    assertEquals("2.1.0", result.versionName)
    assertEquals(7, result.versionCode)
    assertEquals("com.negm.demo", result.packageId)
    assertTrue(result.hasEasJson)
  }

  @Test
  fun detectsAndroidNativeProject() {
    val bytes =
      createZipBytes(
        mapOf(
          "settings.gradle.kts" to """rootProject.name = "NativeSample"""",
          "build.gradle.kts" to """plugins { id("com.android.application") apply false }""",
          "app/build.gradle.kts" to
            """android { defaultConfig { applicationId = "com.negm.nativeapp" versionCode = 3 versionName = "1.4.0" } }""",
          "app/src/main/AndroidManifest.xml" to """<manifest package="com.negm.nativeapp"/>""",
        )
      )

    val result =
      ZipProjectInspector.inspect(ByteArrayInputStream(bytes), "native.zip", bytes.size.toLong())

    assertTrue(result.isSafe)
    assertTrue(result.isReadyToBuild)
    assertEquals(ProjectType.ANDROID_NATIVE, result.projectType)
    assertEquals("NativeSample", result.appName)
    assertEquals("com.negm.nativeapp", result.packageId)
    assertEquals("1.4.0", result.versionName)
    assertEquals(3, result.versionCode)
  }

  @Test
  fun rejectsZipSlipEntries() {
    val bytes =
      createZipBytes(
        mapOf(
          "../outside.txt" to "malicious",
          "package.json" to """{"name":"bad","dependencies":{"expo":"52.0.0"}}""",
        )
      )

    val result =
      ZipProjectInspector.inspect(ByteArrayInputStream(bytes), "evil.zip", bytes.size.toLong())

    assertFalse(result.isSafe)
    assertFalse(result.isReadyToBuild)
    assertTrue(result.securityIssues.any { it.contains("ZIP Slip") })
  }

  @Test
  fun detectsPrebuiltApkInsideZip() {
    val bytes =
      createZipBytes(
        mapOf(
          "dist/my-release-app.apk" to "PK\u0003\u0004dummy",
        )
      )

    val result =
      ZipProjectInspector.inspect(ByteArrayInputStream(bytes), "release.zip", bytes.size.toLong())

    assertTrue(result.isSafe)
    assertTrue(result.isReadyToBuild)
    assertEquals(ProjectType.PREBUILT_APK_ZIP, result.projectType)
    assertEquals("dist/my-release-app.apk", result.embeddedApkEntry)
  }
}
