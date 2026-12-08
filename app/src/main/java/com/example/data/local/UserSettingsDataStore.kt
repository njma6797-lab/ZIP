package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import com.example.domain.model.BuildProfile
import com.example.domain.model.OutputFormat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.negmDataStore by preferencesDataStore(name = "negm_settings")

data class UserBuilderSettings(
  val serverUrl: String,
  val defaultFormat: OutputFormat,
  val defaultProfile: BuildProfile,
  val defaultPackagePrefix: String,
  val savedKeystoreAlias: String,
  val hasSavedExpoToken: Boolean,
)

class UserSettingsDataStore(private val context: Context) {
  private object Keys {
    val SERVER_URL = stringPreferencesKey("server_url")
    val DEFAULT_FORMAT = stringPreferencesKey("default_format")
    val DEFAULT_PROFILE = stringPreferencesKey("default_profile")
    val DEFAULT_PKG_PREFIX = stringPreferencesKey("default_pkg_prefix")
    val KEYSTORE_ALIAS = stringPreferencesKey("keystore_alias")
    val EXPO_TOKEN = stringPreferencesKey("expo_token")
    val API_KEY = stringPreferencesKey("api_key")
  }

  private val fallbackServerUrl: String
    get() = BuildConfig.NEGM_BUILD_SERVER_URL.ifBlank { "http://10.0.2.2:4000" }

  val settingsFlow: Flow<UserBuilderSettings> =
    context.negmDataStore.data.map { prefs ->
      val fmtRaw = prefs[Keys.DEFAULT_FORMAT] ?: OutputFormat.APK.name
      val profRaw = prefs[Keys.DEFAULT_PROFILE] ?: BuildProfile.PREVIEW.name
      UserBuilderSettings(
        serverUrl = prefs[Keys.SERVER_URL]?.takeIf { it.isNotBlank() } ?: fallbackServerUrl,
        defaultFormat =
          runCatching { OutputFormat.valueOf(fmtRaw) }.getOrDefault(OutputFormat.APK),
        defaultProfile =
          runCatching { BuildProfile.valueOf(profRaw) }.getOrDefault(BuildProfile.PREVIEW),
        defaultPackagePrefix = prefs[Keys.DEFAULT_PKG_PREFIX] ?: "com.negm",
        savedKeystoreAlias = prefs[Keys.KEYSTORE_ALIAS] ?: "",
        hasSavedExpoToken = !prefs[Keys.EXPO_TOKEN].isNullOrBlank(),
      )
    }

  val expoTokenFlow: Flow<String> = context.negmDataStore.data.map { it[Keys.EXPO_TOKEN] ?: "" }
  val apiKeyFlow: Flow<String> = context.negmDataStore.data.map { it[Keys.API_KEY] ?: "" }

  suspend fun saveServerUrl(url: String) {
    val clean = url.trim().trimEnd('/')
    context.negmDataStore.edit { it[Keys.SERVER_URL] = clean }
  }

  suspend fun saveBuildPreferences(
    format: OutputFormat,
    profile: BuildProfile,
    packagePrefix: String,
    keystoreAlias: String,
  ) {
    context.negmDataStore.edit {
      it[Keys.DEFAULT_FORMAT] = format.name
      it[Keys.DEFAULT_PROFILE] = profile.name
      it[Keys.DEFAULT_PKG_PREFIX] = packagePrefix.trim()
      it[Keys.KEYSTORE_ALIAS] = keystoreAlias.trim()
    }
  }

  suspend fun saveCredentials(expoToken: String?, apiKey: String?) {
    context.negmDataStore.edit { prefs ->
      if (expoToken != null) {
        if (expoToken.isBlank()) prefs.remove(Keys.EXPO_TOKEN)
        else prefs[Keys.EXPO_TOKEN] = expoToken.trim()
      }
      if (apiKey != null) {
        if (apiKey.isBlank()) prefs.remove(Keys.API_KEY)
        else prefs[Keys.API_KEY] = apiKey.trim()
      }
    }
  }
}
