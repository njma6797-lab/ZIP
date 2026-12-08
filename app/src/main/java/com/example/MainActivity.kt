package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.components.CinematicBackground
import com.example.ui.screens.BuildMonitorScreen
import com.example.ui.screens.DashboardUploadScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.NegmBuilderTheme
import com.example.ui.theme.ObsidianSurface
import com.example.ui.viewmodel.BuilderTab
import com.example.ui.viewmodel.BuilderViewModel

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        NegmBuilderTheme {
          NegmBuilderApp()
        }
      }
    }
  }
}

@Composable
fun NegmBuilderApp(viewModel: BuilderViewModel = viewModel()) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(uiState.snackbarMessage) {
    val msg = uiState.snackbarMessage
    if (msg != null) {
      snackbarHostState.showSnackbar(msg)
      viewModel.clearSnackbar()
    }
  }

  if (uiState.activeTab != BuilderTab.UPLOAD) {
    BackHandler { viewModel.selectTab(BuilderTab.UPLOAD) }
  }

  CinematicBackground {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
      val useRail = maxWidth >= 700.dp

      Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
          if (!useRail) {
            NavigationBar(containerColor = ObsidianSurface.copy(alpha = 0.94f)) {
              BuilderTab.entries.forEach { tab ->
                val selected = uiState.activeTab == tab
                NavigationBarItem(
                  selected = selected,
                  onClick = { viewModel.selectTab(tab) },
                  icon = {
                    Icon(
                      imageVector = tabIcon(tab, selected),
                      contentDescription = tab.labelAr,
                    )
                  },
                  label = { Text(tab.labelAr) },
                  modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                )
              }
            }
          }
        },
      ) { innerPadding ->
        Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
          if (useRail) {
            NavigationRail(containerColor = ObsidianSurface.copy(alpha = 0.94f)) {
              BuilderTab.entries.forEach { tab ->
                val selected = uiState.activeTab == tab
                NavigationRailItem(
                  selected = selected,
                  onClick = { viewModel.selectTab(tab) },
                  icon = {
                    Icon(
                      imageVector = tabIcon(tab, selected),
                      contentDescription = tab.labelAr,
                    )
                  },
                  label = { Text(tab.labelAr) },
                  modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                )
              }
            }
          }

          Box(
            modifier = Modifier.weight(1f).fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
          ) {
            Box(modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp)) {
              when (uiState.activeTab) {
                BuilderTab.UPLOAD ->
                  DashboardUploadScreen(
                    uiState = uiState,
                    onZipPicked = viewModel::onZipSelected,
                    onRefreshHealth = { viewModel.refreshServerHealth() },
                    onSaveExpoToken = viewModel::saveExpoTokenInline,
                    onSaveServerUrl = viewModel::saveServerUrlInline,
                    onToggleAutoBuild = viewModel::setAutoBuildOnZip,
                    onToggleAutoInstall = viewModel::setAutoInstallOnSuccess,
                    onStartBuild = viewModel::startRealBuild,
                    onOpenSettings = { viewModel.selectTab(BuilderTab.SETTINGS) },
                  )

                BuilderTab.MONITOR ->
                  BuildMonitorScreen(
                    uiState = uiState,
                    onDownloadApk = { viewModel.downloadActiveApk(launchInstallerAfter = false) },
                    onInstallApk = viewModel::installLocalApk,
                    onShareLink = viewModel::shareBuildLink,
                    onNavigateToUpload = { viewModel.selectTab(BuilderTab.UPLOAD) },
                  )

                BuilderTab.HISTORY ->
                  HistoryScreen(
                    history = uiState.history,
                    onOpenBuild = viewModel::openHistoryBuild,
                    onDeleteBuild = viewModel::deleteHistoryItem,
                  )

                BuilderTab.SETTINGS ->
                  SettingsScreen(
                    uiState = uiState,
                    onSaveSettings = viewModel::saveSettings,
                    onUpdateActiveConfig = {
                      appName,
                      packageId,
                      versionName,
                      versionCode,
                      format,
                      profile,
                      useCustomKeystore,
                      keystoreAlias ->
                      viewModel.updateBuildConfig {
                        it.copy(
                          customAppName = appName,
                          customPackageId = packageId,
                          customVersionName = versionName,
                          customVersionCode = versionCode,
                          outputFormat = format,
                          buildProfile = profile,
                          useCustomKeystore = useCustomKeystore,
                          keystoreAlias = keystoreAlias,
                        )
                      }
                    },
                    onKeystorePicked = viewModel::onKeystoreSelected,
                    onKeystorePasswordChanged = viewModel::updateKeystorePassword,
                  )
              }
            }
          }
        }
      }
    }
  }
}

private fun tabIcon(tab: BuilderTab, selected: Boolean) =
  when (tab) {
    BuilderTab.UPLOAD -> if (selected) Icons.Filled.CloudUpload else Icons.Outlined.CloudUpload
    BuilderTab.MONITOR -> if (selected) Icons.Filled.Build else Icons.Outlined.Build
    BuilderTab.HISTORY -> if (selected) Icons.Filled.History else Icons.Outlined.History
    BuilderTab.SETTINGS -> if (selected) Icons.Filled.Settings else Icons.Outlined.Settings
  }
