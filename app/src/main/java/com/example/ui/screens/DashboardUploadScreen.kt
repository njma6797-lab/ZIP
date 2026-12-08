package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.ZipInspectionResult
import com.example.ui.components.GlassCard
import com.example.ui.components.StatMetricCard
import com.example.ui.components.formatBytesReadable
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.BuilderUiState

@Composable
fun DashboardUploadScreen(
  uiState: BuilderUiState,
  onZipPicked: (Uri) -> Unit,
  onRefreshHealth: () -> Unit,
  onSaveExpoToken: (String) -> Unit,
  onSaveServerUrl: (String) -> Unit,
  onToggleAutoBuild: (Boolean) -> Unit,
  onToggleAutoInstall: (Boolean) -> Unit,
  onStartBuild: () -> Unit,
  onOpenSettings: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val zipLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) onZipPicked(uri)
    }

  Column(
    modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    // Hero Banner Card
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(176.dp)
          .clip(RoundedCornerShape(24.dp))
          .border(1.dp, NeonCyan.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
    ) {
      Image(
        painter = painterResource(id = R.drawable.img_hero_banner),
        contentDescription = stringResource(R.string.brand_title),
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(
              Brush.verticalGradient(
                listOf(ObsidianBg.copy(alpha = 0.3f), ObsidianBg.copy(alpha = 0.90f))
              )
            )
            .padding(18.dp)
      ) {
        Column(
          modifier = Modifier.align(Alignment.BottomStart),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Surface(
            color = ElectricBlue.copy(alpha = 0.28f),
            shape = RoundedCornerShape(999.dp),
          ) {
            Text(
              text = "FREE ZERO-KEY ENGINE • PREBUILD & GRADLE",
              style = MaterialTheme.typography.labelSmall,
              color = NeonCyan,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
          }
          Text(
            text = stringResource(R.string.brand_title),
            style = MaterialTheme.typography.displaySmall,
            color = TextPrimary,
          )
          Text(
            text = stringResource(R.string.brand_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
          )
        }
      }
    }

    // Dashboard Counters
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      StatMetricCard(
        title = "بناء ناجح",
        value = uiState.successCount.toString(),
        accent = EmeraldSuccess,
        modifier = Modifier.weight(1f),
      )
      StatMetricCard(
        title = "عمليات فاشلة",
        value = uiState.failureCount.toString(),
        accent = CrimsonError,
        modifier = Modifier.weight(1f),
      )
      StatMetricCard(
        title = "إجمالي السجل",
        value = uiState.history.size.toString(),
        accent = NeonCyan,
        modifier = Modifier.weight(1f),
      )
    }

    // Server Connection Status Card
    val health = uiState.serverHealth
    GlassCard(highlighted = health.isOnline) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.weight(1f),
        ) {
          Box(
            modifier =
              Modifier.size(38.dp)
                .clip(CircleShape)
                .background(
                  if (health.isOnline) EmeraldSuccess.copy(alpha = 0.18f)
                  else CrimsonError.copy(alpha = 0.16f)
                ),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector =
                if (health.isOnline) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
              contentDescription = "حالة الخادم",
              tint = if (health.isOnline) EmeraldSuccess else CrimsonError,
              modifier = Modifier.size(20.dp),
            )
          }
          Spacer(modifier = Modifier.width(12.dp))
          Column {
            Text(
              text = if (health.isOnline) "محرك البناء متصل" else "محرك البناء غير متصل",
              style = MaterialTheme.typography.titleMedium,
              color = TextPrimary,
            )
            Text(
              text = health.messageAr,
              style = MaterialTheme.typography.bodyMedium,
              color = TextSecondary,
            )
            if (health.isOnline) {
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text =
                  "EAS: ${if (health.easAvailable) "جاهز" else "غير متاح"} • Gradle: ${if (health.gradleAvailable) "جاهز" else "غير متاح"} • قيد التنفيذ: ${health.activeJobs}",
                style = MaterialTheme.typography.labelSmall,
                color = NeonCyan,
              )
            }
          }
        }
        IconButton(
          onClick = onRefreshHealth,
          modifier = Modifier.size(48.dp).testTag("refresh_health_button"),
        ) {
          if (health.checking) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
          } else {
            Icon(
              imageVector = Icons.Filled.Refresh,
              contentDescription = "تحديث الاتصال",
              tint = NeonCyan,
            )
          }
        }
      }
      if (!health.isOnline) {
        Spacer(modifier = Modifier.height(10.dp))
        var inlineServerUrl by
          remember(uiState.settings?.serverUrl) {
            mutableStateOf(uiState.settings?.serverUrl ?: "http://10.0.2.2:4000")
          }
        OutlinedTextField(
          value = inlineServerUrl,
          onValueChange = { inlineServerUrl = it },
          label = { Text("رابط الخادم المجاني / المؤقت (Render / Cloudflared / Ngrok)") },
          leadingIcon = { Icon(Icons.Filled.Link, contentDescription = null) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("inline_server_url_input"),
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Button(
            onClick = { onSaveServerUrl(inlineServerUrl) },
            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
          ) {
            Text("اتصال بالخادم")
          }
          OutlinedButton(
            onClick = onOpenSettings,
            modifier = Modifier.weight(0.6f).heightIn(min = 48.dp),
          ) {
            Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("الإعدادات")
          }
        }
      }
    }

    // Quick Expo Token & Auto-Build/Install Card
    GlassCard {
      var tokenDraft by remember { mutableStateOf("") }
      var showToken by remember { mutableStateOf(false) }
      val tokenSaved = uiState.settings?.hasSavedExpoToken == true

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Filled.Key, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(20.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "Expo Access Token (للبناء التلقائي)",
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
          )
        }
        if (tokenSaved) {
          Surface(
            color = EmeraldSuccess.copy(alpha = 0.16f),
            shape = RoundedCornerShape(999.dp),
          ) {
            Text(
              text = "محفوظ ✓",
              style = MaterialTheme.typography.labelSmall,
              color = EmeraldSuccess,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(8.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = tokenDraft,
          onValueChange = { tokenDraft = it },
          label = {
            Text(
              if (tokenSaved) "تم حفظ Expo Token (أدخل جديداً للتحديث)"
              else "الصق Expo Token هنا (اختياري لـ EAS)"
            )
          },
          visualTransformation =
            if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
          trailingIcon = {
            IconButton(onClick = { showToken = !showToken }) {
              Icon(
                imageVector =
                  if (showToken) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                contentDescription = "إظهار التوكن",
              )
            }
          },
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("inline_expo_token_input"),
        )
        Button(
          onClick = {
            onSaveExpoToken(tokenDraft)
            tokenDraft = ""
          },
          enabled = tokenDraft.isNotBlank(),
          colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
          modifier = Modifier.heightIn(min = 48.dp).testTag("save_inline_expo_token_button"),
        ) {
          Text("حفظ")
        }
      }

      Spacer(modifier = Modifier.height(10.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "بدء البناء تلقائياً فور رفع ملف ZIP",
          style = MaterialTheme.typography.bodyMedium,
          color = TextSecondary,
        )
        Switch(
          checked = uiState.autoBuildOnZip,
          onCheckedChange = onToggleAutoBuild,
        )
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "تحميل وتثبيت APK تلقائياً عند نجاح البناء",
          style = MaterialTheme.typography.bodyMedium,
          color = TextSecondary,
        )
        Switch(
          checked = uiState.autoInstallOnSuccess,
          onCheckedChange = onToggleAutoInstall,
        )
      }
    }

    // ZIP Upload Dropzone
    GlassCard(highlighted = true) {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
              Brush.linearGradient(
                listOf(
                  ElectricBlue.copy(alpha = 0.14f),
                  NeonCyan.copy(alpha = 0.08f),
                )
              )
            )
            .border(1.5.dp, NeonCyan.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .clickable {
              zipLauncher.launch(
                arrayOf("application/zip", "application/x-zip-compressed", "*/*")
              )
            }
            .padding(20.dp)
            .testTag("upload_zip_button"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Box(
          modifier =
            Modifier.size(56.dp)
              .clip(CircleShape)
              .background(NeonCyan.copy(alpha = 0.18f)),
          contentAlignment = Alignment.Center,
        ) {
          if (uiState.isInspectingZip) {
            CircularProgressIndicator(color = NeonCyan, modifier = Modifier.size(28.dp))
          } else {
            Icon(
              imageVector = Icons.Filled.FolderZip,
              contentDescription = stringResource(R.string.upload_zip_cta),
              tint = NeonCyan,
              modifier = Modifier.size(30.dp),
            )
          }
        }
        Text(
          text =
            if (uiState.isInspectingZip) "جارٍ فحص بنية الأرشيف وأمانه..."
            else stringResource(R.string.upload_zip_cta),
          style = MaterialTheme.typography.titleMedium,
          color = TextPrimary,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = "يدعم مشاريع Expo و React Native و Android Native مع كشف ZIP Slip والملفات الناقصة قبل البناء",
          style = MaterialTheme.typography.bodyMedium,
          color = TextSecondary,
        )
      }
    }

    if (uiState.inspectionError != null) {
      GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Filled.Warning, contentDescription = null, tint = CrimsonError)
          Spacer(modifier = Modifier.width(10.dp))
          Text(
            text = uiState.inspectionError,
            style = MaterialTheme.typography.bodyMedium,
            color = CrimsonError,
          )
        }
      }
    }

    // Inspected Project Details Card
    AnimatedVisibility(visible = uiState.zipInspection != null) {
      uiState.zipInspection?.let { info ->
        ProjectInspectionCard(
          info = info,
          serverOnline = health.isOnline,
          selectedFormatLabel = uiState.buildConfig.outputFormat.labelAr,
          selectedProfileLabel = uiState.buildConfig.buildProfile.labelAr,
          onStartBuild = onStartBuild,
          onOpenSettings = onOpenSettings,
        )
      }
    }

    Spacer(modifier = Modifier.height(16.dp))
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProjectInspectionCard(
  info: ZipInspectionResult,
  serverOnline: Boolean,
  selectedFormatLabel: String,
  selectedProfileLabel: String,
  onStartBuild: () -> Unit,
  onOpenSettings: () -> Unit,
) {
  GlassCard(highlighted = info.isReadyToBuild) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = info.appName,
          style = MaterialTheme.typography.headlineSmall,
          color = TextPrimary,
        )
        Text(
          text = info.packageId,
          style = MaterialTheme.typography.labelSmall,
          color = NeonCyan,
        )
      }
      Surface(
        shape = RoundedCornerShape(999.dp),
        color = ElectricBlue.copy(alpha = 0.25f),
      ) {
        Text(
          text = info.projectType.badge,
          style = MaterialTheme.typography.labelSmall,
          color = NeonCyan,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
      }
    }

    Spacer(modifier = Modifier.height(12.dp))

    // Key Metadata Chips
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      MetaTag("النوع: ${info.projectType.labelAr}", NeonCyan)
      MetaTag("الإصدار: ${info.versionName} (${info.versionCode})", TextPrimary)
      MetaTag("الحجم: ${formatBytesReadable(info.archiveSizeBytes)}", TextSecondary)
      MetaTag("الملفات: ${info.entryCount}", TextSecondary)
      info.sdkVersion?.let { MetaTag("SDK: $it", NeonCyan) }
      MetaTag(
        text = if (info.isSafe) "فحص الأمان: سليم" else "تحذير أمني",
        color = if (info.isSafe) EmeraldSuccess else CrimsonError,
      )
    }

    if (info.securityIssues.isNotEmpty()) {
      Spacer(modifier = Modifier.height(12.dp))
      info.securityIssues.forEach { issue ->
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            Icons.Filled.Security,
            contentDescription = null,
            tint = CrimsonError,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(issue, color = CrimsonError, style = MaterialTheme.typography.bodyMedium)
        }
      }
    }

    if (info.preBuildErrors.isNotEmpty()) {
      Spacer(modifier = Modifier.height(12.dp))
      Text(
        text = "أخطاء تمنع البناء:",
        style = MaterialTheme.typography.labelMedium,
        color = CrimsonError,
      )
      info.preBuildErrors.forEach { err ->
        Text("• $err", style = MaterialTheme.typography.bodyMedium, color = CrimsonError)
      }
    }

    if (info.preBuildWarnings.isNotEmpty()) {
      Spacer(modifier = Modifier.height(10.dp))
      info.preBuildWarnings.forEach { warn ->
        Row(verticalAlignment = Alignment.Top) {
          Icon(
            Icons.Filled.Warning,
            contentDescription = null,
            tint = AmberWarn,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(warn, style = MaterialTheme.typography.bodyMedium, color = AmberWarn)
        }
      }
    }

    if (info.detectedFiles.isNotEmpty()) {
      Spacer(modifier = Modifier.height(12.dp))
      Text(
        text = "الملفات المكتشفة:",
        style = MaterialTheme.typography.labelMedium,
        color = TextSecondary,
      )
      Spacer(modifier = Modifier.height(6.dp))
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        info.detectedFiles.forEach { file ->
          Row(
            modifier =
              Modifier.clip(RoundedCornerShape(8.dp))
                .background(ObsidianElevated)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              Icons.Filled.CheckCircle,
              contentDescription = null,
              tint = EmeraldSuccess,
              modifier = Modifier.size(13.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(file, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(14.dp))
    Text(
      text = "الإعداد النشط: $selectedFormatLabel • $selectedProfileLabel",
      style = MaterialTheme.typography.labelMedium,
      color = TextSecondary,
    )
    Spacer(modifier = Modifier.height(10.dp))

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      OutlinedButton(
        onClick = onOpenSettings,
        modifier = Modifier.weight(0.4f).heightIn(min = 48.dp),
      ) {
        Text("تخصيص")
      }
      Button(
        onClick = onStartBuild,
        enabled = info.isReadyToBuild,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = ElectricBlue,
            contentColor = TextPrimary,
          ),
        modifier =
          Modifier.weight(0.6f).heightIn(min = 48.dp).testTag("start_build_button"),
      ) {
        Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = stringResource(R.string.start_build_cta),
          fontWeight = FontWeight.Bold,
        )
      }
    }
  }
}

@Composable
private fun MetaTag(text: String, color: Color) {
  Surface(
    shape = RoundedCornerShape(10.dp),
    color = ObsidianElevated,
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelMedium,
      color = color,
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
    )
  }
}
