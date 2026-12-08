package com.example.domain.model

enum class ProjectType(val labelAr: String, val badge: String) {
  EXPO("مشروع Expo", "EXPO"),
  REACT_NATIVE("مشروع React Native", "RN"),
  ANDROID_NATIVE("مشروع Android Native", "GRADLE"),
  PREBUILT_APK_ZIP("أرشيف APK جاهز للتثبيت", "APK"),
  UNKNOWN("نوع مشروع غير معروف", "UNKNOWN"),
}

enum class OutputFormat(val apiValue: String, val labelAr: String) {
  APK("apk", "APK (تثبيت مباشر)"),
  AAB("aab", "AAB (حزمة متجر)"),
}

enum class BuildProfile(val apiValue: String, val labelAr: String) {
  DEVELOPMENT("development", "Development"),
  PREVIEW("preview", "Preview"),
  PRODUCTION("production", "Production"),
}

enum class BuildStage(val stepNumber: Int, val labelAr: String, val baseProgress: Float) {
  QUEUED(0, "في قائمة الانتظار", 0.03f),
  RECEIVING(1, "استقبال ملف المشروع", 0.10f),
  EXTRACTING(2, "استخراج الملفات", 0.22f),
  INSPECTING(3, "فحص المشروع", 0.34f),
  INSTALLING_DEPS(4, "تثبيت المكتبات", 0.48f),
  PREPARING_ANDROID(5, "تجهيز بيئة Android", 0.64f),
  COMPILING(6, "تجميع التطبيق", 0.78f),
  PACKAGING_APK(7, "إنشاء APK", 0.90f),
  VERIFYING_APK(8, "التحقق من الملف النهائي", 0.96f),
  SUCCEEDED(8, "اكتمل البناء بنجاح", 1.0f),
  FAILED(0, "فشل عملية البناء", 0.0f);

  companion object {
    val pipelineStages =
      listOf(
        RECEIVING,
        EXTRACTING,
        INSPECTING,
        INSTALLING_DEPS,
        PREPARING_ANDROID,
        COMPILING,
        PACKAGING_APK,
        VERIFYING_APK,
      )

    fun fromApi(raw: String?): BuildStage =
      when (raw?.uppercase()) {
        "QUEUED" -> QUEUED
        "RECEIVING" -> RECEIVING
        "EXTRACTING" -> EXTRACTING
        "INSPECTING" -> INSPECTING
        "INSTALLING_DEPS" -> INSTALLING_DEPS
        "PREPARING_ANDROID" -> PREPARING_ANDROID
        "COMPILING" -> COMPILING
        "PACKAGING_APK" -> PACKAGING_APK
        "VERIFYING_APK" -> VERIFYING_APK
        "SUCCEEDED" -> SUCCEEDED
        "FAILED" -> FAILED
        else -> QUEUED
      }
  }
}

data class ZipInspectionResult(
  val archiveFileName: String,
  val archiveSizeBytes: Long,
  val uncompressedSizeBytes: Long,
  val entryCount: Int,
  val isSafe: Boolean,
  val securityIssues: List<String>,
  val projectType: ProjectType,
  val appName: String,
  val versionName: String,
  val versionCode: Int,
  val packageId: String,
  val sdkVersion: String?,
  val detectedFiles: List<String>,
  val missingFiles: List<String>,
  val preBuildWarnings: List<String>,
  val preBuildErrors: List<String>,
  val hasEasJson: Boolean,
  val hasTsConfig: Boolean,
  val embeddedApkEntry: String? = null,
) {
  val isReadyToBuild: Boolean
    get() = isSafe && projectType != ProjectType.UNKNOWN && preBuildErrors.isEmpty()
}

data class BuildConfigOptions(
  val outputFormat: OutputFormat = OutputFormat.APK,
  val buildProfile: BuildProfile = BuildProfile.PREVIEW,
  val customAppName: String = "",
  val customPackageId: String = "",
  val customVersionName: String = "1.0.0",
  val customVersionCode: Int = 1,
  val useCustomKeystore: Boolean = false,
  val keystoreAlias: String = "",
)

data class ServerHealthState(
  val isOnline: Boolean = false,
  val checking: Boolean = false,
  val serverVersion: String? = null,
  val engineMode: String? = null,
  val easAvailable: Boolean = false,
  val gradleAvailable: Boolean = false,
  val activeJobs: Int = 0,
  val queuedJobs: Int = 0,
  val messageAr: String = "لم يتم فحص الاتصال بالخادم بعد",
)

data class ActiveBuildState(
  val buildId: String? = null,
  val appName: String = "",
  val packageId: String = "",
  val versionName: String = "",
  val projectType: ProjectType = ProjectType.UNKNOWN,
  val outputFormat: OutputFormat = OutputFormat.APK,
  val buildProfile: BuildProfile = BuildProfile.PREVIEW,
  val stage: BuildStage = BuildStage.QUEUED,
  val progress: Float = 0f,
  val uploadProgress: Float = 0f,
  val isUploading: Boolean = false,
  val isPolling: Boolean = false,
  val queuePosition: Int = 0,
  val logs: List<String> = emptyList(),
  val errorMessage: String? = null,
  val failedStage: String? = null,
  val failedFile: String? = null,
  val apkDownloadUrl: String? = null,
  val apkFileName: String? = null,
  val apkSizeBytes: Long = 0L,
  val apkSha256: String? = null,
  val localApkPath: String? = null,
  val isDownloadingApk: Boolean = false,
  val downloadProgress: Float = 0f,
  val durationMs: Long = 0L,
)
