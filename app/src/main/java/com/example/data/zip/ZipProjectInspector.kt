package com.example.data.zip

import com.example.domain.model.ProjectType
import com.example.domain.model.ZipInspectionResult
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipInputStream
import org.json.JSONObject

object ZipProjectInspector {
  private const val MAX_ENTRY_COUNT = 15_000
  private const val MAX_UNCOMPRESSED_BYTES = 600L * 1024L * 1024L
  private const val MAX_TEXT_FILE_BYTES = 2 * 1024 * 1024

  private val dangerousExtensions =
    setOf(".exe", ".bat", ".cmd", ".ps1", ".vbs", ".dll", ".scr", ".msi")

  fun inspect(
    inputStream: InputStream,
    archiveFileName: String,
    archiveSizeBytes: Long,
  ): ZipInspectionResult {
    val securityIssues = mutableListOf<String>()
    val allPaths = mutableListOf<String>()
    val textFiles = mutableMapOf<String, String>()
    var entryCount = 0
    var totalUncompressed = 0L

    ZipInputStream(inputStream).use { zis ->
      var entry = zis.nextEntry
      while (entry != null) {
        entryCount++
        val rawName = entry.name ?: ""

        if (entryCount > MAX_ENTRY_COUNT) {
          securityIssues.add("تجاوز الأرشيف الحد الأقصى المسموح لعدد الملفات ($MAX_ENTRY_COUNT).")
          break
        }

        if (isUnsafeEntryPath(rawName)) {
          securityIssues.add("تم اكتشاف محاولة ZIP Slip أو مسار غير آمن: $rawName")
        }

        val lowerName = rawName.lowercase()
        if (!entry.isDirectory && dangerousExtensions.any { lowerName.endsWith(it) }) {
          securityIssues.add("ملف تنفيذي خطير غير مسموح به داخل المشروع: $rawName")
        }

        if (!entry.isDirectory) {
          allPaths.add(rawName)
          val declaredSize = entry.size
          if (declaredSize > 0) {
            totalUncompressed += declaredSize
          }
          if (totalUncompressed > MAX_UNCOMPRESSED_BYTES) {
            securityIssues.add("الحجم الإجمالي بعد فك الضغط يتجاوز الحد الآمن (600 MB).")
            break
          }

          val shouldCapture = shouldReadContent(rawName)
          if (shouldCapture) {
            val bytes = readBoundedBytes(zis, MAX_TEXT_FILE_BYTES)
            if (declaredSize < 0) {
              totalUncompressed += bytes.size
            }
            textFiles[rawName] = String(bytes, StandardCharsets.UTF_8)
          } else {
            val skipped = drainEntryAndCount(zis, MAX_UNCOMPRESSED_BYTES - totalUncompressed)
            if (declaredSize < 0) {
              totalUncompressed += skipped
            }
          }
        }
        zis.closeEntry()
        entry = zis.nextEntry
      }
    }

    if (entryCount == 0) {
      securityIssues.add("ملف ZIP فارغ أو تالف ولا يحتوي على أي ملفات.")
    }

    val rootPrefix = detectSingleRootPrefix(allPaths)
    val normalizedPaths = allPaths.map { it.removePrefix(rootPrefix) }.filter { it.isNotBlank() }
    val normalizedTexts =
      textFiles.entries.associate { (k, v) -> k.removePrefix(rootPrefix) to v }

    val packageJsonText = normalizedTexts["package.json"]
    val appJsonText = normalizedTexts["app.json"]
    val easJsonText = normalizedTexts["eas.json"]
    val tsConfigText = normalizedTexts["tsconfig.json"]
    val appBuildGradle =
      normalizedTexts["app/build.gradle.kts"]
        ?: normalizedTexts["app/build.gradle"]
        ?: normalizedTexts["android/app/build.gradle.kts"]
        ?: normalizedTexts["android/app/build.gradle"]
    val settingsGradle =
      normalizedTexts["settings.gradle.kts"] ?: normalizedTexts["settings.gradle"]
    val androidManifest =
      normalizedTexts["app/src/main/AndroidManifest.xml"]
        ?: normalizedTexts["android/app/src/main/AndroidManifest.xml"]

    val packageJson = packageJsonText?.let { runCatching { JSONObject(it) }.getOrNull() }
    val appJson = appJsonText?.let { runCatching { JSONObject(it) }.getOrNull() }
    val expoObj = appJson?.optJSONObject("expo") ?: appJson

    val dependencies = mutableSetOf<String>()
    packageJson?.optJSONObject("dependencies")?.keys()?.forEach { dependencies.add(it) }
    packageJson?.optJSONObject("devDependencies")?.keys()?.forEach { dependencies.add(it) }

    val hasGradleRoot =
      normalizedPaths.any {
        it == "build.gradle" || it == "build.gradle.kts" || it == "settings.gradle" || it == "settings.gradle.kts"
      }
    val hasAndroidAppModule =
      normalizedPaths.any {
        it == "app/build.gradle" ||
          it == "app/build.gradle.kts" ||
          it == "app/src/main/AndroidManifest.xml"
      }

    val embeddedApkRaw =
      allPaths.firstOrNull { it.lowercase().endsWith(".apk") }
    val embeddedApkNorm = embeddedApkRaw?.removePrefix(rootPrefix)

    val projectType =
      when {
        packageJson != null && dependencies.contains("expo") -> ProjectType.EXPO
        packageJson != null && dependencies.contains("react-native") -> ProjectType.REACT_NATIVE
        hasGradleRoot || hasAndroidAppModule -> ProjectType.ANDROID_NATIVE
        expoObj != null && (expoObj.has("slug") || expoObj.has("android")) -> ProjectType.EXPO
        embeddedApkNorm != null -> ProjectType.PREBUILT_APK_ZIP
        else -> ProjectType.UNKNOWN
      }

    var appName = archiveFileName.substringBeforeLast(".")
    var versionName = "1.0.0"
    var versionCode = 1
    var packageId = "com.negm.app"
    var sdkVersion: String? = null

    when (projectType) {
      ProjectType.EXPO,
      ProjectType.REACT_NATIVE -> {
        val pkgName = packageJson?.optString("name")?.takeIf { it.isNotBlank() }
        val pkgVer = packageJson?.optString("version")?.takeIf { it.isNotBlank() }
        val expoName = expoObj?.optString("name")?.takeIf { it.isNotBlank() }
        val expoVer = expoObj?.optString("version")?.takeIf { it.isNotBlank() }
        val androidObj = expoObj?.optJSONObject("android")
        val expoPkg = androidObj?.optString("package")?.takeIf { it.isNotBlank() }
        val expoVerCode = androidObj?.optInt("versionCode", 0) ?: 0

        appName = expoName ?: pkgName ?: appName
        versionName = expoVer ?: pkgVer ?: versionName
        if (expoVerCode > 0) versionCode = expoVerCode
        packageId =
          expoPkg
            ?: extractApplicationIdFromGradle(appBuildGradle)
            ?: sanitizePackageId(appName)
        sdkVersion =
          expoObj?.optString("sdkVersion")?.takeIf { it.isNotBlank() }
            ?: packageJson?.optJSONObject("dependencies")?.optString("expo")?.takeIf { it.isNotBlank() }
      }

      ProjectType.ANDROID_NATIVE -> {
        appName =
          extractRootProjectName(settingsGradle)
            ?: extractManifestLabel(androidManifest)
            ?: appName
        packageId =
          extractApplicationIdFromGradle(appBuildGradle)
            ?: extractManifestPackage(androidManifest)
            ?: sanitizePackageId(appName)
        versionName = extractVersionNameFromGradle(appBuildGradle) ?: versionName
        versionCode = extractVersionCodeFromGradle(appBuildGradle) ?: versionCode
        sdkVersion = extractCompileSdkFromGradle(appBuildGradle)
      }

      ProjectType.PREBUILT_APK_ZIP -> {
        appName = embeddedApkNorm?.substringAfterLast('/')?.substringBeforeLast('.') ?: appName
        packageId = sanitizePackageId(appName)
      }

      ProjectType.UNKNOWN -> Unit
    }

    val detectedFiles = mutableListOf<String>()
    val missingFiles = mutableListOf<String>()
    val warnings = mutableListOf<String>()
    val errors = mutableListOf<String>()

    fun trackFile(path: String, requiredForProject: Boolean, missingMsg: String) {
      if (normalizedPaths.contains(path)) {
        detectedFiles.add(path)
      } else if (requiredForProject) {
        missingFiles.add(path)
        errors.add(missingMsg)
      }
    }

    when (projectType) {
      ProjectType.EXPO -> {
        trackFile("package.json", true, "ملف package.json غير موجود.")
        if (normalizedPaths.contains("app.json") ||
          normalizedPaths.contains("app.config.js") ||
          normalizedPaths.contains("app.config.ts")
        ) {
          detectedFiles.add(
            listOf("app.json", "app.config.js", "app.config.ts").first { normalizedPaths.contains(it) }
          )
        } else {
          missingFiles.add("app.json")
          errors.add("ملف app.json أو app.config.js مفقود لمشروع Expo.")
        }

        if (easJsonText != null) {
          detectedFiles.add("eas.json")
          val easOk = runCatching { JSONObject(easJsonText).has("build") }.getOrDefault(false)
          if (!easOk) {
            warnings.add("ملف eas.json لا يحتوي على قسم build؛ سيستخدم الخادم إعداد APK القياسي.")
          }
        } else {
          missingFiles.add("eas.json")
          warnings.add("ملف eas.json غير موجود؛ سيقوم محرك البناء بتوليد إعداد APK تلقائياً عند التشغيل.")
        }

        if (expoObj?.optJSONObject("android")?.optString("package").isNullOrBlank()) {
          warnings.add("لم يتم تحديد android.package في app.json؛ يمكنك ضبط Package ID من الإعدادات المتقدمة.")
        }

        if (tsConfigText != null) {
          detectedFiles.add("tsconfig.json")
        }
      }

      ProjectType.REACT_NATIVE -> {
        trackFile("package.json", true, "ملف package.json غير موجود.")
        val hasAndroidFolder = normalizedPaths.any { it.startsWith("android/") }
        if (hasAndroidFolder) {
          detectedFiles.add("android/")
        } else {
          missingFiles.add("android/")
          errors.add("مجلد android/ مفقود في مشروع React Native العاري.")
        }
        if (appBuildGradle == null) {
          missingFiles.add("android/app/build.gradle")
          errors.add("ملف android/app/build.gradle غير موجود.")
        } else {
          detectedFiles.add("android/app/build.gradle")
        }
      }

      ProjectType.ANDROID_NATIVE -> {
        if (normalizedPaths.contains("build.gradle.kts")) detectedFiles.add("build.gradle.kts")
        else if (normalizedPaths.contains("build.gradle")) detectedFiles.add("build.gradle")
        else {
          missingFiles.add("build.gradle")
          errors.add("ملف build.gradle الرئيسي غير موجود.")
        }

        if (normalizedPaths.contains("app/build.gradle.kts")) detectedFiles.add("app/build.gradle.kts")
        else if (normalizedPaths.contains("app/build.gradle")) detectedFiles.add("app/build.gradle")
        else {
          missingFiles.add("app/build.gradle")
          errors.add("ملف app/build.gradle الخاص بوحدة التطبيق غير موجود.")
        }

        if (androidManifest != null) {
          detectedFiles.add("app/src/main/AndroidManifest.xml")
        } else {
          missingFiles.add("app/src/main/AndroidManifest.xml")
          errors.add("ملف AndroidManifest.xml مفقود.")
        }
      }

      ProjectType.PREBUILT_APK_ZIP -> {
        embeddedApkNorm?.let { detectedFiles.add(it) }
      }

      ProjectType.UNKNOWN -> {
        errors.add(
          "تعذّر التعرف على نوع المشروع: تأكد من وجود package.json (لـ Expo / React Native) أو build.gradle (لـ Android Native) داخل الأرشيف."
        )
      }
    }

    return ZipInspectionResult(
      archiveFileName = archiveFileName,
      archiveSizeBytes = archiveSizeBytes,
      uncompressedSizeBytes = totalUncompressed,
      entryCount = entryCount,
      isSafe = securityIssues.isEmpty(),
      securityIssues = securityIssues,
      projectType = projectType,
      appName = appName,
      versionName = versionName,
      versionCode = versionCode,
      packageId = packageId,
      sdkVersion = sdkVersion,
      detectedFiles = detectedFiles.distinct(),
      missingFiles = missingFiles.distinct(),
      preBuildWarnings = warnings,
      preBuildErrors = errors,
      hasEasJson = easJsonText != null,
      hasTsConfig = tsConfigText != null,
      embeddedApkEntry = embeddedApkRaw,
    )
  }

  internal fun isUnsafeEntryPath(rawName: String): Boolean {
    if (rawName.isBlank()) return true
    if (rawName.contains('\u0000')) return true
    val normalized = rawName.replace('\\', '/')
    if (normalized.startsWith("/")) return true
    if (Regex("^[A-Za-z]:").containsMatchIn(normalized)) return true
    return normalized.split("/").any { it == ".." }
  }

  private fun detectSingleRootPrefix(paths: List<String>): String {
    if (paths.isEmpty()) return ""
    val topLevels = paths.map { it.substringBefore("/") }.distinct()
    if (topLevels.size == 1 && paths.all { it.contains("/") }) {
      val candidate = "${topLevels.first()}/"
      val knownRoots = setOf("app", "src", "android", "ios", "assets")
      if (topLevels.first().lowercase() !in knownRoots) {
        return candidate
      }
    }
    return ""
  }

  private fun shouldReadContent(rawName: String): Boolean {
    val name = rawName.substringAfterLast('/')
    return name in
      setOf(
        "package.json",
        "app.json",
        "eas.json",
        "tsconfig.json",
        "build.gradle",
        "build.gradle.kts",
        "settings.gradle",
        "settings.gradle.kts",
        "AndroidManifest.xml",
      )
  }

  private fun readBoundedBytes(zis: ZipInputStream, maxBytes: Int): ByteArray {
    val buffer = ByteArray(8192)
    val out = ByteArrayOutputStream()
    var total = 0
    while (true) {
      val read = zis.read(buffer)
      if (read <= 0) break
      if (total + read <= maxBytes) {
        out.write(buffer, 0, read)
        total += read
      } else {
        val remaining = maxBytes - total
        if (remaining > 0) out.write(buffer, 0, remaining)
        break
      }
    }
    return out.toByteArray()
  }

  private fun drainEntryAndCount(zis: ZipInputStream, maxRemaining: Long): Long {
    val buffer = ByteArray(8192)
    var total = 0L
    while (true) {
      val read = zis.read(buffer)
      if (read <= 0) break
      total += read
      if (total > maxRemaining) break
    }
    return total
  }

  private fun extractApplicationIdFromGradle(text: String?): String? {
    if (text == null) return null
    val match = Regex("""applicationId\s*=?\s*["']([a-zA-Z0-9_.]+)["']""").find(text)
    return match?.groupValues?.getOrNull(1)
  }

  private fun extractVersionNameFromGradle(text: String?): String? {
    if (text == null) return null
    val match = Regex("""versionName\s*=?\s*["']([^"']+)["']""").find(text)
    return match?.groupValues?.getOrNull(1)
  }

  private fun extractVersionCodeFromGradle(text: String?): Int? {
    if (text == null) return null
    val match = Regex("""versionCode\s*=?\s*(\d+)""").find(text)
    return match?.groupValues?.getOrNull(1)?.toIntOrNull()
  }

  private fun extractCompileSdkFromGradle(text: String?): String? {
    if (text == null) return null
    val match = Regex("""compileSdk\s*(?:=|\{[^}]*release\()\s*(\d+)""").find(text)
    return match?.groupValues?.getOrNull(1)?.let { "API $it" }
  }

  private fun extractRootProjectName(text: String?): String? {
    if (text == null) return null
    val match = Regex("""rootProject\.name\s*=\s*["']([^"']+)["']""").find(text)
    return match?.groupValues?.getOrNull(1)
  }

  private fun extractManifestPackage(text: String?): String? {
    if (text == null) return null
    val match = Regex("""package\s*=\s*["']([a-zA-Z0-9_.]+)["']""").find(text)
    return match?.groupValues?.getOrNull(1)
  }

  private fun extractManifestLabel(text: String?): String? {
    if (text == null) return null
    val match = Regex("""android:label\s*=\s*["']([^"@][^"']*)["']""").find(text)
    return match?.groupValues?.getOrNull(1)
  }

  private fun sanitizePackageId(name: String): String {
    val clean = name.lowercase().replace(Regex("[^a-z0-9]"), "").ifBlank { "negmapp" }
    return "com.negm.$clean"
  }
}
