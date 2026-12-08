package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.OpenableColumns
import com.example.data.local.BuildHistoryDao
import com.example.data.local.BuildHistoryEntity
import com.example.data.local.UserBuilderSettings
import com.example.data.local.UserSettingsDataStore
import com.example.data.remote.BuildEngineClientFactory
import com.example.data.remote.BuildStatusResponse
import com.example.data.remote.ProgressFileRequestBody
import com.example.data.zip.ZipProjectInspector
import com.example.domain.model.BuildConfigOptions
import com.example.domain.model.BuildProfile
import com.example.domain.model.BuildStage
import com.example.domain.model.OutputFormat
import com.example.domain.model.ProjectType
import com.example.domain.model.ServerHealthState
import com.example.domain.model.ZipInspectionResult
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody

data class CopiedUploadFile(
  val tempFile: File,
  val displayName: String,
  val sizeBytes: Long,
)

class BuilderRepository(
  private val context: Context,
  private val historyDao: BuildHistoryDao,
  private val settingsStore: UserSettingsDataStore,
) {
  val buildHistoryFlow: Flow<List<BuildHistoryEntity>> = historyDao.observeAllBuilds()
  val successCountFlow: Flow<Int> = historyDao.observeSuccessCount()
  val failureCountFlow: Flow<Int> = historyDao.observeFailureCount()
  val settingsFlow: Flow<UserBuilderSettings> = settingsStore.settingsFlow

  suspend fun checkServerHealth(overrideUrl: String? = null): ServerHealthState =
    withContext(Dispatchers.IO) {
      val url = overrideUrl?.takeIf { it.isNotBlank() } ?: settingsStore.settingsFlow.first().serverUrl
      runCatching {
        val api = BuildEngineClientFactory.create(url)
        val resp = api.health()
        val body = resp.body()
        if (resp.isSuccessful && body != null && body.ok) {
          ServerHealthState(
            isOnline = true,
            serverVersion = body.version,
            easAvailable = body.easAvailable,
            gradleAvailable = body.gradleAvailable,
            activeJobs = body.activeJobs,
            queuedJobs = body.queuedJobs,
            messageAr = "متصل بمحرك البناء الحقيقي ($url)",
          )
        } else {
          ServerHealthState(
            isOnline = false,
            messageAr = "الخادم استجاب برمز ${resp.code()} — تأكد من تشغيل NEGM Build Engine.",
          )
        }
      }
        .getOrElse { ex ->
          ServerHealthState(
            isOnline = false,
            messageAr = "تعذّر الاتصال بمحرك البناء ($url): ${ex.localizedMessage ?: "غير متاح"}",
          )
        }
    }

  suspend fun copyAndInspectZip(uri: Uri): Result<Pair<CopiedUploadFile, ZipInspectionResult>> =
    withContext(Dispatchers.IO) {
      runCatching {
        val displayName = queryDisplayName(uri) ?: "project.zip"
        val cacheDir = File(context.cacheDir, "uploads").apply { mkdirs() }
        val target = File(cacheDir, "upload_${System.currentTimeMillis()}.zip")
        context.contentResolver.openInputStream(uri)?.use { input ->
          FileOutputStream(target).use { output -> input.copyTo(output) }
        } ?: error("تعذّر فتح ملف ZIP المحدد.")

        val size = target.length()
        val inspection =
          FileInputStream(target).use { fis ->
            ZipProjectInspector.inspect(fis, displayName, size)
          }
        CopiedUploadFile(target, displayName, size) to inspection
      }
    }

  suspend fun submitBuild(
    copiedFile: CopiedUploadFile,
    inspection: ZipInspectionResult,
    config: BuildConfigOptions,
    keystoreUri: Uri?,
    keystorePassword: String?,
    onUploadProgress: (Float) -> Unit,
  ): Result<String> =
    withContext(Dispatchers.IO) {
      runCatching {
        val settings = settingsStore.settingsFlow.first()
        val expoToken = settingsStore.expoTokenFlow.first().takeIf { it.isNotBlank() }
        val apiKey = settingsStore.apiKeyFlow.first().takeIf { it.isNotBlank() }
        val api = BuildEngineClientFactory.create(settings.serverUrl)

        val zipBody =
          ProgressFileRequestBody(
            file = copiedFile.tempFile,
            contentType = "application/zip".toMediaTypeOrNull(),
            onProgress = onUploadProgress,
          )
        val zipPart = MultipartBody.Part.createFormData("projectZip", copiedFile.displayName, zipBody)

        var tempKeystore: File? = null
        val keystorePart =
          if (config.useCustomKeystore && keystoreUri != null) {
            val ksDir = File(context.cacheDir, "keystores").apply { mkdirs() }
            val ksFile = File(ksDir, "ks_${System.currentTimeMillis()}.jks")
            context.contentResolver.openInputStream(keystoreUri)?.use { input ->
              FileOutputStream(ksFile).use { out -> input.copyTo(out) }
            }
            tempKeystore = ksFile
            MultipartBody.Part.createFormData(
              "keystoreFile",
              "upload.jks",
              ksFile.asRequestBody("application/octet-stream".toMediaTypeOrNull()),
            )
          } else {
            null
          }

        try {
          val textType = "text/plain".toMediaTypeOrNull()
          val appName = config.customAppName.ifBlank { inspection.appName }
          val packageId = config.customPackageId.ifBlank { inspection.packageId }
          val versionName = config.customVersionName.ifBlank { inspection.versionName }
          val versionCode = config.customVersionCode.coerceAtLeast(1)

          val resp =
            api.startBuild(
              projectZip = zipPart,
              projectType = inspection.projectType.name.toRequestBody(textType),
              outputFormat = config.outputFormat.apiValue.toRequestBody(textType),
              buildProfile = config.buildProfile.apiValue.toRequestBody(textType),
              appName = appName.toRequestBody(textType),
              packageId = packageId.toRequestBody(textType),
              versionName = versionName.toRequestBody(textType),
              versionCode = versionCode.toString().toRequestBody(textType),
              keystoreAlias = config.keystoreAlias.toRequestBody(textType),
              keystoreFile = keystorePart,
              expoToken = expoToken,
              apiKey = apiKey,
              keystorePassword = keystorePassword?.takeIf { it.isNotBlank() },
            )

          val body = resp.body()
          if (!resp.isSuccessful || body == null) {
            val errBody = resp.errorBody()?.string().orEmpty()
            error("فشل إرسال المشروع إلى محرك البناء (${resp.code()}): $errBody")
          }

          historyDao.upsertBuild(
            BuildHistoryEntity(
              buildId = body.buildId,
              appName = appName,
              packageId = packageId,
              versionName = versionName,
              versionCode = versionCode,
              projectType = inspection.projectType.name,
              outputFormat = config.outputFormat.apiValue,
              buildProfile = config.buildProfile.apiValue,
              status = body.status,
              stage = body.stage ?: BuildStage.QUEUED.name,
              apkDownloadUrl = null,
              apkFileName = null,
              apkSizeBytes = 0L,
              apkSha256 = null,
              localApkPath = null,
              errorMessage = null,
              failedStage = null,
              failedFile = null,
              logsPreview = "",
              durationMs = 0L,
              createdAtMs = System.currentTimeMillis(),
            )
          )

          body.buildId
        } finally {
          tempKeystore?.delete()
        }
      }
    }

  suspend fun pollBuildStatus(buildId: String): Result<BuildStatusResponse> =
    withContext(Dispatchers.IO) {
      runCatching {
        val settings = settingsStore.settingsFlow.first()
        val apiKey = settingsStore.apiKeyFlow.first().takeIf { it.isNotBlank() }
        val api = BuildEngineClientFactory.create(settings.serverUrl)
        val resp = api.getBuildStatus(buildId, apiKey)
        val body = resp.body()
        if (!resp.isSuccessful || body == null) {
          error("تعذّر متابعة حالة البناء (${resp.code()}).")
        }

        val resolvedApkUrl =
          body.apkUrl?.let { raw ->
            if (raw.startsWith("http")) raw else "${settings.serverUrl}$raw"
          }

        historyDao.upsertBuild(
          BuildHistoryEntity(
            buildId = body.buildId,
            appName = body.appName ?: "NEGM App",
            packageId = body.packageId ?: "com.negm.app",
            versionName = body.versionName ?: "1.0.0",
            versionCode = body.versionCode,
            projectType = body.projectType ?: ProjectType.EXPO.name,
            outputFormat = body.outputFormat ?: OutputFormat.APK.apiValue,
            buildProfile = body.buildProfile ?: BuildProfile.PREVIEW.apiValue,
            status = body.status,
            stage = body.stage,
            apkDownloadUrl = resolvedApkUrl,
            apkFileName = body.apkFileName,
            apkSizeBytes = body.apkSizeBytes,
            apkSha256 = body.apkSha256,
            localApkPath = null,
            errorMessage = body.errorMessage,
            failedStage = body.failedStage,
            failedFile = body.failedFile,
            logsPreview = body.logs.takeLast(12).joinToString("\n"),
            durationMs = body.durationMs,
            createdAtMs = System.currentTimeMillis(),
          )
        )

        body.copy(apkUrl = resolvedApkUrl)
      }
    }

  suspend fun downloadAndVerifyApk(
    buildId: String,
    preferredFileName: String,
    expectedSha256: String?,
    onProgress: (Float) -> Unit,
  ): Result<File> =
    withContext(Dispatchers.IO) {
      runCatching {
        val settings = settingsStore.settingsFlow.first()
        val apiKey = settingsStore.apiKeyFlow.first().takeIf { it.isNotBlank() }
        val api = BuildEngineClientFactory.create(settings.serverUrl)
        val resp = api.downloadApk(buildId, apiKey)
        val body = resp.body()
        if (!resp.isSuccessful || body == null) {
          error("فشل تحميل ملف APK من الخادم (${resp.code()}).")
        }

        val downloadsDir =
          context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: File(context.cacheDir, "apks")
        downloadsDir.mkdirs()
        val safeName = preferredFileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val outFile = File(downloadsDir, safeName)

        val total = body.contentLength()
        var downloaded = 0L
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(16 * 1024)

        body.byteStream().use { input ->
          FileOutputStream(outFile).use { output ->
            while (true) {
              val read = input.read(buffer)
              if (read == -1) break
              output.write(buffer, 0, read)
              digest.update(buffer, 0, read)
              downloaded += read
              if (total > 0) {
                onProgress((downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f))
              }
            }
          }
        }

        if (outFile.length() < 1024L) {
          outFile.delete()
          error("الملف المحمّل غير صالح أو فارغ.")
        }

        val magic = ByteArray(4)
        FileInputStream(outFile).use { it.read(magic) }
        val isZipHeader =
          magic[0] == 0x50.toByte() &&
            magic[1] == 0x4B.toByte() &&
            magic[2] == 0x03.toByte() &&
            magic[3] == 0x04.toByte()
        if (!isZipHeader) {
          outFile.delete()
          error("الملف المحمّل ليس حزمة APK صالحة (ترويسة PK مفقودة).")
        }

        if (!expectedSha256.isNullOrBlank()) {
          val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
          if (!actualSha.equals(expectedSha256, ignoreCase = true)) {
            outFile.delete()
            error("فشل التحقق من بصمة SHA-256 للملف المحمّل.")
          }
        }

        historyDao.updateLocalApkPath(buildId, outFile.absolutePath)
        outFile
      }
    }

  suspend fun saveServerUrl(url: String) = settingsStore.saveServerUrl(url)

  suspend fun saveBuildPreferences(
    format: OutputFormat,
    profile: BuildProfile,
    packagePrefix: String,
    keystoreAlias: String,
  ) = settingsStore.saveBuildPreferences(format, profile, packagePrefix, keystoreAlias)

  suspend fun saveCredentials(expoToken: String?, apiKey: String?) =
    settingsStore.saveCredentials(expoToken, apiKey)

  suspend fun deleteBuildRecord(buildId: String) = historyDao.deleteById(buildId)

  private fun queryDisplayName(uri: Uri): String? {
    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
      val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
      if (idx >= 0 && cursor.moveToFirst()) {
        return cursor.getString(idx)
      }
    }
    return uri.lastPathSegment?.substringAfterLast('/')
  }
}
