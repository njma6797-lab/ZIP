package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BuildCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.BuildStage
import com.example.ui.components.GlassCard
import com.example.ui.components.StagePipelineRow
import com.example.ui.components.formatBytesReadable
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.BuilderUiState

@Composable
fun BuildMonitorScreen(
  uiState: BuilderUiState,
  onDownloadApk: () -> Unit,
  onInstallApk: (String) -> Unit,
  onShareLink: (String?, String) -> Unit,
  onNavigateToUpload: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val build = uiState.activeBuild

  if (build.buildId == null && !build.isUploading && build.stage != BuildStage.FAILED) {
    Box(
      modifier = modifier.fillMaxSize().padding(24.dp),
      contentAlignment = Alignment.Center,
    ) {
      GlassCard(highlighted = true) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(12.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.BuildCircle,
            contentDescription = null,
            tint = NeonCyan,
            modifier = Modifier.size(56.dp),
          )
          Text(
            text = "لا توجد عملية بناء نشطة حالياً",
            style = MaterialTheme.typography.headlineSmall,
            color = TextPrimary,
          )
          Text(
            text = "ارفع ملف مشروع ZIP من شاشة الرفع لمتابعة مراحل البناء الثمانية الفعلية لحظة بلحظة.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
          )
          Button(
            onClick = onNavigateToUpload,
            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
            modifier = Modifier.heightIn(min = 48.dp),
          ) {
            Text("الانتقال لرفع مشروع")
          }
        }
      }
    }
    return
  }

  Column(
    modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    // Active Build Progress Card
    val percent = (build.progress * 100).toInt().coerceIn(0, 100)
    val isFailed = build.stage == BuildStage.FAILED
    val isSucceeded = build.stage == BuildStage.SUCCEEDED

    GlassCard(highlighted = !isFailed) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = build.appName.ifBlank { "مشروع قيد البناء" },
            style = MaterialTheme.typography.headlineSmall,
            color = TextPrimary,
          )
          Text(
            text = "${build.packageId} • v${build.versionName} • ${build.outputFormat.apiValue.uppercase()}",
            style = MaterialTheme.typography.labelSmall,
            color = NeonCyan,
          )
        }
        Text(
          text = "$percent%",
          style = MaterialTheme.typography.displaySmall,
          color =
            when {
              isSucceeded -> EmeraldSuccess
              isFailed -> CrimsonError
              else -> NeonCyan
            },
        )
      }

      Spacer(modifier = Modifier.height(12.dp))
      LinearProgressIndicator(
        progress = { build.progress.coerceIn(0f, 1f) },
        color =
          when {
            isSucceeded -> EmeraldSuccess
            isFailed -> CrimsonError
            else -> NeonCyan
          },
        trackColor = ObsidianElevated,
        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(999.dp)),
      )
      Spacer(modifier = Modifier.height(8.dp))
      Text(
        text =
          when {
            build.isUploading ->
              "جارٍ رفع الأرشيف للخادم (${(build.uploadProgress * 100).toInt()}%)"
            build.queuePosition > 1 && build.stage == BuildStage.QUEUED ->
              "في قائمة الانتظار — الترتيب: #${build.queuePosition}"
            else -> build.stage.labelAr
          },
        style = MaterialTheme.typography.labelMedium,
        color = TextSecondary,
      )
    }

    // 8 Real Build Stages
    GlassCard {
      Text(
        text = "مراحل محرك البناء الحقيقية",
        style = MaterialTheme.typography.titleMedium,
        color = TextPrimary,
      )
      Spacer(modifier = Modifier.height(10.dp))
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BuildStage.pipelineStages.forEach { stage ->
          StagePipelineRow(
            stage = stage,
            currentStage = build.stage,
            isFailed = isFailed,
          )
        }
      }
    }

    // Verified Result Card on Success
    AnimatedVisibility(visible = isSucceeded && !build.apkDownloadUrl.isNullOrBlank()) {
      GlassCard(highlighted = true) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = EmeraldSuccess,
            modifier = Modifier.size(28.dp),
          )
          Spacer(modifier = Modifier.width(10.dp))
          Column {
            Text(
              text = "تم بناء والتحقق من الملف بنجاح",
              style = MaterialTheme.typography.titleMedium,
              color = EmeraldSuccess,
            )
            Text(
              text = "الملف جاهز للتثبيت على أندرويد",
              style = MaterialTheme.typography.bodyMedium,
              color = TextSecondary,
            )
          }
        }

        Spacer(modifier = Modifier.height(12.dp))
        ResultMetaRow("اسم التطبيق", build.appName)
        ResultMetaRow("الإصدار", build.versionName)
        ResultMetaRow("الحجم الحقيقي", formatBytesReadable(build.apkSizeBytes))
        ResultMetaRow("الملف", build.apkFileName ?: "app.apk")
        build.apkSha256?.let { sha ->
          ResultMetaRow("SHA-256", sha.take(24) + "...")
        }

        if (build.isDownloadingApk) {
          Spacer(modifier = Modifier.height(10.dp))
          LinearProgressIndicator(
            progress = { build.downloadProgress },
            color = EmeraldSuccess,
            trackColor = ObsidianElevated,
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(999.dp)),
          )
        }

        Spacer(modifier = Modifier.height(14.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Button(
            onClick = onDownloadApk,
            enabled = !build.isDownloadingApk,
            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
            modifier =
              Modifier.weight(1f).heightIn(min = 48.dp).testTag("download_apk_button"),
          ) {
            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.download_apk_cta))
          }

          OutlinedButton(
            onClick = { onShareLink(build.apkDownloadUrl, build.appName) },
            modifier =
              Modifier.weight(1f).heightIn(min = 48.dp).testTag("share_apk_button"),
          ) {
            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.share_link_cta))
          }
        }

        val localPath = build.localApkPath
        if (!localPath.isNullOrBlank()) {
          Spacer(modifier = Modifier.height(10.dp))
          Button(
            onClick = { onInstallApk(localPath) },
            colors =
              ButtonDefaults.buttonColors(
                containerColor = EmeraldSuccess,
                contentColor = ObsidianBg,
              ),
            modifier =
              Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("install_apk_button"),
          ) {
            Icon(
              Icons.Filled.InstallMobile,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.install_apk_cta), fontWeight = FontWeight.Bold)
          }
        }
      }
    }

    // Real Error Diagnostics Card on Failure
    AnimatedVisibility(visible = isFailed) {
      GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            Icons.Filled.ErrorOutline,
            contentDescription = null,
            tint = CrimsonError,
            modifier = Modifier.size(26.dp),
          )
          Spacer(modifier = Modifier.width(10.dp))
          Text(
            text = "تقرير فشل البناء الفعلي",
            style = MaterialTheme.typography.titleMedium,
            color = CrimsonError,
          )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
          text = build.errorMessage ?: "حدث خطأ أثناء تنفيذ عملية البناء.",
          style = MaterialTheme.typography.bodyLarge,
          color = TextPrimary,
        )
        build.failedStage?.let {
          Spacer(modifier = Modifier.height(6.dp))
          Text("المرحلة المتأثرة: $it", style = MaterialTheme.typography.labelMedium, color = CrimsonError)
        }
        build.failedFile?.let {
          Text("الملف المرتبط: $it", style = MaterialTheme.typography.labelSmall, color = NeonCyan)
        }
      }
    }

    // Live Build Console Logs
    if (build.logs.isNotEmpty()) {
      GlassCard {
        Text(
          text = "سجل محرك البناء المباشر",
          style = MaterialTheme.typography.titleMedium,
          color = TextPrimary,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = ObsidianBg,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            build.logs.takeLast(35).forEach { line ->
              Text(
                text = line,
                style = MaterialTheme.typography.labelSmall,
                color = if (line.contains("فشل") || line.contains("error", true)) CrimsonError else TextMuted,
              )
            }
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(16.dp))
  }
}

@Composable
private fun ResultMetaRow(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(text = label, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
    Text(text = value, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
  }
}
