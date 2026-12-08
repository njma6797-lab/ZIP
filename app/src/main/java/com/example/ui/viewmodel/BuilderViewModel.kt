package com.example.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.FirebaseAvailability
import com.example.core.FirebaseStatus
import com.example.data.local.BuildHistoryEntity
import com.example.data.local.NegmDatabase
import com.example.data.local.UserBuilderSettings
import com.example.data.local.UserSettingsDataStore
import com.example.data.repository.BuilderRepository
import com.example.data.repository.CopiedUploadFile
import com.example.domain.model.ActiveBuildState
import com.example.domain.model.BuildConfigOptions
import com.example.domain.model.BuildProfile
import com.example.domain.model.BuildStage
import com.example.domain.model.OutputFormat
import com.example.domain.model.ProjectType
import com.example.domain.model.ServerHealthState
import com.example.domain.model.ZipInspectionResult
import java.io.File
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class BuilderTab(val labelAr: String) {
  UPLOAD("الرفع"),
  MONITOR("البناء"),
  HISTORY("السجل"),
  SETTINGS("الإعدادات"),
}

data class BuilderUiState(
  val activeTab: BuilderTab = BuilderTab.UPLOAD,
  val serverHealth: ServerHealthState = ServerHealthState(),
  val settings: UserBuilderSettings? = null,
  val firebaseStatus: FirebaseStatus? = null,
  val isInspectingZip: Boolean = false,
  val zipInspection: ZipInspectionResult? = null,
  val inspectionError: String? = null,
  val buildConfig: BuildConfigOptions = BuildConfigOptions(),
  val selectedKeystoreName: String? = null,
  val activeBuild: ActiveBuildState = ActiveBuildState(),
  val history: List<BuildHistoryEntity> = emptyList(),
  val successCount: Int = 0,
  val failureCount: Int = 0,
  val autoBuildOnZip: Boolean = true,
  val autoInstallOnSuccess: Boolean = true,
  val snackbarMessage: String? = null,
)

class BuilderViewModel(application: Application) : AndroidViewModel(application) {
  private val database = NegmDatabase.getInstance(application)
  private val settingsStore = UserSettingsDataStore(application)
  private val repository =
    BuilderRepository(application, database.buildHistoryDao(), settingsStore)

  private val _uiState =
    MutableStateFlow(
      BuilderUiState(firebaseStatus = FirebaseAvailability.inspect(application))
    )
  val uiState: StateFlow<BuilderUiState> = _uiState.asStateFlow()

  private var copiedUploadFile: CopiedUploadFile? = null
  private var selectedKeystoreUri: Uri? = null
  private var pendingKeystorePassword: String? = null
  private var pollingJob: Job? = null

  init {
    viewModelScope.launch {
      repository.settingsFlow.collectLatest { settings ->
        _uiState.update { state ->
          state.copy(
            settings = settings,
            buildConfig =
              if (state.zipInspection == null) {
                state.buildConfig.copy(
                  outputFormat = settings.defaultFormat,
                  buildProfile = settings.defaultProfile,
                  keystoreAlias =
                    state.buildConfig.keystoreAlias.ifBlank { settings.savedKeystoreAlias },
                )
              } else {
                state.buildConfig
              },
          )
        }
      }
    }

    viewModelScope.launch {
      repository.buildHistoryFlow.collectLatest { list ->
        _uiState.update { it.copy(history = list) }
      }
    }
    viewModelScope.launch {
      repository.successCountFlow.collectLatest { count ->
        _uiState.update { it.copy(successCount = count) }
      }
    }
    viewModelScope.launch {
      repository.failureCountFlow.collectLatest { count ->
        _uiState.update { it.copy(failureCount = count) }
      }
    }

    refreshServerHealth()
  }

  fun selectTab(tab: BuilderTab) {
    _uiState.update { it.copy(activeTab = tab) }
  }

  fun clearSnackbar() {
    _uiState.update { it.copy(snackbarMessage = null) }
  }

  fun setAutoBuildOnZip(enabled: Boolean) {
    _uiState.update { it.copy(autoBuildOnZip = enabled) }
  }

  fun setAutoInstallOnSuccess(enabled: Boolean) {
    _uiState.update { it.copy(autoInstallOnSuccess = enabled) }
  }

  fun saveExpoTokenInline(token: String) {
    viewModelScope.launch {
      repository.saveCredentials(expoToken = token, apiKey = null)
      _uiState.update {
        it.copy(
          snackbarMessage =
            if (token.isBlank()) "تم مسح Expo Token." else "تم حفظ Expo Token بنجاح."
        )
      }
    }
  }

  fun saveServerUrlInline(url: String) {
    viewModelScope.launch {
      repository.saveServerUrl(url)
      refreshServerHealth(url)
    }
  }

  fun refreshServerHealth(overrideUrl: String? = null) {
    viewModelScope.launch {
      _uiState.update {
        it.copy(serverHealth = it.serverHealth.copy(checking = true))
      }
      val result = repository.checkServerHealth(overrideUrl)
      _uiState.update { it.copy(serverHealth = result.copy(checking = false)) }
    }
  }

  fun onZipSelected(uri: Uri) {
    viewModelScope.launch {
      _uiState.update {
        it.copy(isInspectingZip = true, inspectionError = null)
      }
      val res = repository.copyAndInspectZip(uri)
      res
        .onSuccess { (copied, inspection) ->
          copiedUploadFile = copied
          _uiState.update { state ->
            state.copy(
              isInspectingZip = false,
              zipInspection = inspection,
              inspectionError = null,
              buildConfig =
                state.buildConfig.copy(
                  customAppName = inspection.appName,
                  customPackageId = inspection.packageId,
                  customVersionName = inspection.versionName,
                  customVersionCode = inspection.versionCode,
                ),
            )
          }
          if (_uiState.value.autoBuildOnZip && inspection.isReadyToBuild) {
            startRealBuild()
          }
        }
        .onFailure { ex ->
          _uiState.update {
            it.copy(
              isInspectingZip = false,
              zipInspection = null,
              inspectionError = ex.localizedMessage ?: "تعذّر قراءة ملف ZIP.",
            )
          }
        }
    }
  }

  fun onKeystoreSelected(uri: Uri, displayName: String?) {
    selectedKeystoreUri = uri
    _uiState.update {
      it.copy(
        selectedKeystoreName = displayName ?: "keystore.jks",
        buildConfig = it.buildConfig.copy(useCustomKeystore = true),
      )
    }
  }

  fun updateKeystorePassword(password: String) {
    pendingKeystorePassword = password
  }

  fun updateBuildConfig(transform: (BuildConfigOptions) -> BuildConfigOptions) {
    _uiState.update { it.copy(buildConfig = transform(it.buildConfig)) }
  }

  fun startRealBuild() {
    val copied = copiedUploadFile
    val inspection = _uiState.value.zipInspection
    if (copied == null || inspection == null || !inspection.isReadyToBuild) {
      _uiState.update {
        it.copy(snackbarMessage = "يرجى اختيار مشروع ZIP سليم وخالٍ من الأخطاء أولاً.")
      }
      return
    }

    val cfg = _uiState.value.buildConfig
    val appName = cfg.customAppName.ifBlank { inspection.appName }
    val packageId = cfg.customPackageId.ifBlank { inspection.packageId }
    val versionName = cfg.customVersionName.ifBlank { inspection.versionName }

    if (inspection.projectType == ProjectType.PREBUILT_APK_ZIP && inspection.embeddedApkEntry != null) {
      viewModelScope.launch {
        pollingJob?.cancel()
        val res =
          repository.extractAndVerifyEmbeddedApk(
            copiedFile = copied,
            apkEntryName = inspection.embeddedApkEntry,
            appName = appName,
            packageId = packageId,
            versionName = versionName,
          )
        res
          .onSuccess { (buildId, outFile, sha) ->
            _uiState.update {
              it.copy(
                activeTab = BuilderTab.MONITOR,
                activeBuild =
                  ActiveBuildState(
                    buildId = buildId,
                    appName = appName,
                    packageId = packageId,
                    versionName = versionName,
                    projectType = ProjectType.PREBUILT_APK_ZIP,
                    stage = BuildStage.SUCCEEDED,
                    progress = 1.0f,
                    apkDownloadUrl = outFile.absolutePath,
                    apkFileName = outFile.name,
                    apkSizeBytes = outFile.length(),
                    apkSha256 = sha,
                    localApkPath = outFile.absolutePath,
                    logs =
                      listOf(
                        "تم استخراج ${outFile.name} من أرشيف ZIP",
                        "تم التحقق من AndroidManifest.xml وبصمة SHA-256",
                      ),
                  ),
              )
            }
            if (_uiState.value.autoInstallOnSuccess) {
              installLocalApk(outFile.absolutePath)
            }
          }
          .onFailure { ex ->
            _uiState.update {
              it.copy(
                activeTab = BuilderTab.MONITOR,
                activeBuild =
                  ActiveBuildState(
                    appName = appName,
                    stage = BuildStage.FAILED,
                    errorMessage = ex.localizedMessage ?: "فشل التحقق من APK داخل الأرشيف.",
                  ),
              )
            }
          }
      }
      return
    }

    viewModelScope.launch {
      pollingJob?.cancel()
      if (!_uiState.value.serverHealth.isOnline) {
        val probed = repository.checkServerHealth()
        _uiState.update { it.copy(serverHealth = probed) }
      }
      _uiState.update {
        it.copy(
          activeTab = BuilderTab.MONITOR,
          activeBuild =
            ActiveBuildState(
              appName = appName,
              packageId = packageId,
              versionName = versionName,
              projectType = inspection.projectType,
              outputFormat = cfg.outputFormat,
              buildProfile = cfg.buildProfile,
              stage = BuildStage.RECEIVING,
              progress = 0.04f,
              uploadProgress = 0f,
              isUploading = true,
              logs = listOf("بدء رفع ملف المشروع (${copied.displayName}) إلى محرك البناء..."),
            ),
        )
      }

      val submitRes =
        repository.submitBuild(
          copiedFile = copied,
          inspection = inspection,
          config = cfg,
          keystoreUri = selectedKeystoreUri,
          keystorePassword = pendingKeystorePassword,
          onUploadProgress = { fraction ->
            _uiState.update { state ->
              state.copy(
                activeBuild =
                  state.activeBuild.copy(
                    uploadProgress = fraction,
                    progress = (fraction * 0.10f).coerceIn(0.01f, 0.10f),
                  )
              )
            }
          },
        )

      submitRes
        .onSuccess { buildId ->
          _uiState.update { state ->
            state.copy(
              activeBuild =
                state.activeBuild.copy(
                  buildId = buildId,
                  isUploading = false,
                  isPolling = true,
                  uploadProgress = 1f,
                )
            )
          }
          startPollingBuild(buildId)
        }
        .onFailure { ex ->
          _uiState.update { state ->
            state.copy(
              activeBuild =
                state.activeBuild.copy(
                  isUploading = false,
                  isPolling = false,
                  stage = BuildStage.FAILED,
                  errorMessage = ex.localizedMessage ?: "فشل الاتصال بمحرك البناء.",
                  failedStage = BuildStage.RECEIVING.labelAr,
                  logs =
                    state.activeBuild.logs +
                      "خطأ: ${ex.localizedMessage ?: "تعذّر الوصول إلى الخادم"}",
                )
            )
          }
        }
    }
  }

  private fun startPollingBuild(buildId: String) {
    pollingJob?.cancel()
    pollingJob =
      viewModelScope.launch {
        while (isActive) {
          val pollRes = repository.pollBuildStatus(buildId)
          pollRes
            .onSuccess { status ->
              val mappedStage = BuildStage.fromApi(status.stage)
              val normalizedProgress =
                when {
                  status.status == "SUCCEEDED" -> 1.0f
                  status.progress > 0 -> (status.progress / 100f).coerceIn(0f, 1f)
                  else -> mappedStage.baseProgress
                }
              val finished = status.status == "SUCCEEDED" || status.status == "FAILED"
              _uiState.update { state ->
                state.copy(
                  activeBuild =
                    state.activeBuild.copy(
                      buildId = status.buildId,
                      appName = status.appName ?: state.activeBuild.appName,
                      packageId = status.packageId ?: state.activeBuild.packageId,
                      versionName = status.versionName ?: state.activeBuild.versionName,
                      outputFormat =
                        if (status.outputFormat == "aab") OutputFormat.AAB else OutputFormat.APK,
                      buildProfile =
                        BuildProfile.entries.firstOrNull {
                          it.apiValue.equals(status.buildProfile, ignoreCase = true)
                        } ?: state.activeBuild.buildProfile,
                      stage =
                        when (status.status) {
                          "SUCCEEDED" -> BuildStage.SUCCEEDED
                          "FAILED" -> BuildStage.FAILED
                          else -> mappedStage
                        },
                      progress = normalizedProgress,
                      queuePosition = status.queuePosition,
                      logs = status.logs,
                      errorMessage = status.errorMessage,
                      failedStage = status.failedStage,
                      failedFile = status.failedFile,
                      apkDownloadUrl = status.apkUrl,
                      apkFileName = status.apkFileName,
                      apkSizeBytes = status.apkSizeBytes,
                      apkSha256 = status.apkSha256,
                      durationMs = status.durationMs,
                      isPolling = !finished,
                    )
                )
              }
              if (finished) {
                if (status.status == "SUCCEEDED" && _uiState.value.autoInstallOnSuccess) {
                  downloadActiveApk(launchInstallerAfter = true)
                }
                return@launch
              }
            }
            .onFailure { ex ->
              _uiState.update { state ->
                state.copy(
                  activeBuild =
                    state.activeBuild.copy(
                      isPolling = false,
                      stage = BuildStage.FAILED,
                      errorMessage = "انقطع الاتصال أثناء متابعة البناء: ${ex.localizedMessage}",
                    )
                )
              }
              return@launch
            }
          delay(2000L)
        }
      }
  }

  fun downloadActiveApk(launchInstallerAfter: Boolean = false) {
    val build = _uiState.value.activeBuild
    val buildId = build.buildId ?: return
    val fileName = build.apkFileName ?: "${build.appName}.apk"
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          activeBuild =
            it.activeBuild.copy(isDownloadingApk = true, downloadProgress = 0f)
        )
      }
      val res =
        repository.downloadAndVerifyApk(
          buildId = buildId,
          preferredFileName = fileName,
          expectedSha256 = build.apkSha256,
          onProgress = { fraction ->
            _uiState.update {
              it.copy(activeBuild = it.activeBuild.copy(downloadProgress = fraction))
            }
          },
        )
      res
        .onSuccess { file ->
          _uiState.update {
            it.copy(
              activeBuild =
                it.activeBuild.copy(
                  isDownloadingApk = false,
                  downloadProgress = 1f,
                  localApkPath = file.absolutePath,
                ),
              snackbarMessage = "تم تحميل الملف والتحقق من بصمته بنجاح: ${file.name}",
            )
          }
          if (launchInstallerAfter) {
            installLocalApk(file.absolutePath)
          }
        }
        .onFailure { ex ->
          _uiState.update {
            it.copy(
              activeBuild = it.activeBuild.copy(isDownloadingApk = false),
              snackbarMessage = ex.localizedMessage ?: "فشل تحميل APK.",
            )
          }
        }
    }
  }

  fun installLocalApk(path: String) {
    val context = getApplication<Application>()
    val file = File(path)
    if (!file.exists()) {
      _uiState.update { it.copy(snackbarMessage = "الملف غير موجود محلياً، أعد التحميل أولاً.") }
      return
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent =
      Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
    runCatching { context.startActivity(intent) }.onFailure {
      _uiState.update { it.copy(snackbarMessage = "تعذّر فتح مثبّت الحزم على هذا الجهاز.") }
    }
  }

  fun shareBuildLink(url: String?, appName: String) {
    if (url.isNullOrBlank()) return
    val context = getApplication<Application>()
    val shareIntent =
      Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "تحميل $appName APK")
        putExtra(Intent.EXTRA_TEXT, "رابط تحميل تطبيق $appName من NEGM APK BUILDER:\n$url")
      }
    val chooser =
      Intent.createChooser(shareIntent, "مشاركة رابط التحميل").apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    context.startActivity(chooser)
  }

  fun openHistoryBuild(entity: BuildHistoryEntity) {
    val stage =
      when (entity.status) {
        "SUCCEEDED" -> BuildStage.SUCCEEDED
        "FAILED" -> BuildStage.FAILED
        else -> BuildStage.fromApi(entity.stage)
      }
    _uiState.update {
      it.copy(
        activeTab = BuilderTab.MONITOR,
        activeBuild =
          ActiveBuildState(
            buildId = entity.buildId,
            appName = entity.appName,
            packageId = entity.packageId,
            versionName = entity.versionName,
            projectType =
              runCatching { ProjectType.valueOf(entity.projectType) }
                .getOrDefault(ProjectType.EXPO),
            outputFormat =
              if (entity.outputFormat == "aab") OutputFormat.AAB else OutputFormat.APK,
            buildProfile =
              BuildProfile.entries.firstOrNull { p ->
                p.apiValue.equals(entity.buildProfile, ignoreCase = true)
              } ?: BuildProfile.PREVIEW,
            stage = stage,
            progress = if (stage == BuildStage.SUCCEEDED) 1f else 0f,
            logs = entity.logsPreview.lines().filter { line -> line.isNotBlank() },
            errorMessage = entity.errorMessage,
            failedStage = entity.failedStage,
            failedFile = entity.failedFile,
            apkDownloadUrl = entity.apkDownloadUrl,
            apkFileName = entity.apkFileName,
            apkSizeBytes = entity.apkSizeBytes,
            apkSha256 = entity.apkSha256,
            localApkPath = entity.localApkPath,
            durationMs = entity.durationMs,
          ),
      )
    }
  }

  fun deleteHistoryItem(buildId: String) {
    viewModelScope.launch { repository.deleteBuildRecord(buildId) }
  }

  fun saveSettings(
    serverUrl: String,
    format: OutputFormat,
    profile: BuildProfile,
    packagePrefix: String,
    keystoreAlias: String,
    expoToken: String?,
    apiKey: String?,
  ) {
    viewModelScope.launch {
      repository.saveServerUrl(serverUrl)
      repository.saveBuildPreferences(format, profile, packagePrefix, keystoreAlias)
      if (expoToken != null || apiKey != null) {
        repository.saveCredentials(expoToken, apiKey)
      }
      refreshServerHealth(serverUrl)
      _uiState.update { it.copy(snackbarMessage = "تم حفظ إعدادات محرك البناء بأمان.") }
    }
  }
}
