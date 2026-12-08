package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.domain.model.BuildProfile
import com.example.domain.model.OutputFormat
import com.example.ui.components.GlassCard
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.BuilderUiState

@Composable
fun SettingsScreen(
  uiState: BuilderUiState,
  onSaveSettings: (
    serverUrl: String,
    format: OutputFormat,
    profile: BuildProfile,
    packagePrefix: String,
    keystoreAlias: String,
    expoToken: String?,
    apiKey: String?,
  ) -> Unit,
  onUpdateActiveConfig: (
    appName: String,
    packageId: String,
    versionName: String,
    versionCode: Int,
    format: OutputFormat,
    profile: BuildProfile,
    useCustomKeystore: Boolean,
    keystoreAlias: String,
  ) -> Unit,
  onKeystorePicked: (Uri, String?) -> Unit,
  onKeystorePasswordChanged: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val settings = uiState.settings
  val activeCfg = uiState.buildConfig

  var serverUrl by remember(settings?.serverUrl) { mutableStateOf(settings?.serverUrl ?: "http://10.0.2.2:4000") }
  var showOptionalKeys by remember { mutableStateOf(false) }
  var expoToken by remember { mutableStateOf("") }
  var apiKey by remember { mutableStateOf("") }
  var appName by remember(activeCfg.customAppName) { mutableStateOf(activeCfg.customAppName) }
  var packageId by remember(activeCfg.customPackageId) { mutableStateOf(activeCfg.customPackageId) }
  var versionName by remember(activeCfg.customVersionName) { mutableStateOf(activeCfg.customVersionName) }
  var versionCodeText by remember(activeCfg.customVersionCode) { mutableStateOf(activeCfg.customVersionCode.toString()) }
  var outputFormat by remember(activeCfg.outputFormat) { mutableStateOf(activeCfg.outputFormat) }
  var buildProfile by remember(activeCfg.buildProfile) { mutableStateOf(activeCfg.buildProfile) }
  var useCustomKeystore by remember(activeCfg.useCustomKeystore) { mutableStateOf(activeCfg.useCustomKeystore) }
  var keystoreAlias by remember(activeCfg.keystoreAlias) { mutableStateOf(activeCfg.keystoreAlias) }
  var keystorePassword by remember { mutableStateOf("") }

  LaunchedEffect(settings) {
    if (settings != null && serverUrl.isBlank()) {
      serverUrl = settings.serverUrl
    }
  }

  val keystoreLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        val name =
          context.contentResolver.query(uri, null, null, null, null)?.use { c ->
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && c.moveToFirst()) c.getString(idx) else null
          }
        onKeystorePicked(uri, name)
        useCustomKeystore = true
      }
    }

  Column(
    modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    Text(
      text = "الإعدادات المتقدمة ومحرك البناء",
      style = MaterialTheme.typography.headlineSmall,
      color = TextPrimary,
    )

    // Backend Connection & Zero-Key Info
    GlassCard(highlighted = true) {
      Text("اتصال محرك البناء المجاني (بدون API Key)", style = MaterialTheme.typography.titleMedium, color = NeonCyan)
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = "يعمل المحرك مباشرة عبر Expo Prebuild + Gradle بدون أي مفاتيح API. انشر backend المجاني عبر render.yaml أو شغّله بـ Docker.",
        style = MaterialTheme.typography.bodyMedium,
        color = TextSecondary,
      )
      Spacer(modifier = Modifier.height(10.dp))

      OutlinedTextField(
        value = serverUrl,
        onValueChange = { serverUrl = it },
        label = { Text("عنوان خادم البناء (URL)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("server_url_input"),
      )
      Spacer(modifier = Modifier.height(8.dp))

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
          selected = serverUrl == "http://10.0.2.2:4000",
          onClick = { serverUrl = "http://10.0.2.2:4000" },
          label = { Text("محاكي: 10.0.2.2") },
        )
        FilterChip(
          selected = serverUrl == "http://127.0.0.1:4000",
          onClick = { serverUrl = "http://127.0.0.1:4000" },
          label = { Text("هاتف USB: 127.0.0.1") },
        )
      }

      TextButton(onClick = { showOptionalKeys = !showOptionalKeys }) {
        Text(
          if (showOptionalKeys) "إخفاء المفاتيح الاختيارية"
          else "مفاتيح اختيارية (فقط إذا أردت EAS السحابي)"
        )
      }

      if (showOptionalKeys) {
        OutlinedTextField(
          value = expoToken,
          onValueChange = { expoToken = it },
          label = {
            Text(
              if (settings?.hasSavedExpoToken == true) "Expo Access Token (محفوظ — اختياري)"
              else "Expo Access Token (اختياري)"
            )
          },
          visualTransformation = PasswordVisualTransformation(),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
          value = apiKey,
          onValueChange = { apiKey = it },
          label = { Text("Builder API Key (اختياري)") },
          visualTransformation = PasswordVisualTransformation(),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }

    // Build Output & Profile Configuration
    GlassCard {
      Text("تخصيص البناء والتطبيق", style = MaterialTheme.typography.titleMedium, color = NeonCyan)
      Spacer(modifier = Modifier.height(10.dp))

      Text("صيغة المخرج", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutputFormat.entries.forEach { fmt ->
          FilterChip(
            selected = outputFormat == fmt,
            onClick = { outputFormat = fmt },
            label = { Text(fmt.labelAr) },
          )
        }
      }

      Spacer(modifier = Modifier.height(10.dp))
      Text("بيئة البناء (Profile)", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BuildProfile.entries.forEach { prof ->
          FilterChip(
            selected = buildProfile == prof,
            onClick = { buildProfile = prof },
            label = { Text(prof.labelAr) },
          )
        }
      }

      Spacer(modifier = Modifier.height(10.dp))
      OutlinedTextField(
        value = appName,
        onValueChange = { appName = it },
        label = { Text("اسم التطبيق المخصص") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      Spacer(modifier = Modifier.height(8.dp))
      OutlinedTextField(
        value = packageId,
        onValueChange = { packageId = it },
        label = { Text("Package ID (مثال: com.company.app)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      Spacer(modifier = Modifier.height(8.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = versionName,
          onValueChange = { versionName = it },
          label = { Text("رقم الإصدار") },
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = versionCodeText,
          onValueChange = { versionCodeText = it.filter(Char::isDigit) },
          label = { Text("Version Code") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
      }
    }

    // Keystore Signing Settings
    GlassCard {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Filled.Key, contentDescription = null, tint = NeonCyan)
          Spacer(modifier = Modifier.width(8.dp))
          Text("التوقيع الرقمي (Keystore)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        }
        Switch(
          checked = useCustomKeystore,
          onCheckedChange = { useCustomKeystore = it },
        )
      }

      if (useCustomKeystore) {
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
          onClick = { keystoreLauncher.launch(arrayOf("*/*")) },
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
          Text(uiState.selectedKeystoreName ?: "اختيار ملف Keystore (.jks / .keystore)")
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
          value = keystoreAlias,
          onValueChange = { keystoreAlias = it },
          label = { Text("Key Alias") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
          value = keystorePassword,
          onValueChange = {
            keystorePassword = it
            onKeystorePasswordChanged(it)
          },
          label = { Text("كلمة مرور Keystore (تُرسل للخادم فقط ولا تُحفظ)") },
          visualTransformation = PasswordVisualTransformation(),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }

    // Firebase / GitHub Compatibility Diagnostics Card
    uiState.firebaseStatus?.let { fb ->
      GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = EmeraldSuccess)
          Spacer(modifier = Modifier.width(8.dp))
          Text("توافق البيئة و GitHub", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(fb.messageAr, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
      }
    }

    Button(
      onClick = {
        val code = versionCodeText.toIntOrNull()?.coerceAtLeast(1) ?: 1
        onUpdateActiveConfig(
          appName,
          packageId,
          versionName.ifBlank { "1.0.0" },
          code,
          outputFormat,
          buildProfile,
          useCustomKeystore,
          keystoreAlias,
        )
        onSaveSettings(
          serverUrl,
          outputFormat,
          buildProfile,
          packageId.substringBeforeLast(".", "com.negm"),
          keystoreAlias,
          expoToken.takeIf { it.isNotBlank() },
          apiKey.takeIf { it.isNotBlank() },
        )
      },
      colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
      modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("save_settings_button"),
    ) {
      Icon(Icons.Filled.Save, contentDescription = null)
      Spacer(modifier = Modifier.width(8.dp))
      Text("حفظ الإعدادات وتطبيق التغييرات")
    }

    Spacer(modifier = Modifier.height(16.dp))
  }
}
