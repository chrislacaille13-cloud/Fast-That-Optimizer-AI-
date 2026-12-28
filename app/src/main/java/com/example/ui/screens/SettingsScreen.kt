package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import kotlinx.coroutines.launch
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.BackgroundStyle
import com.example.data.CardBorderStyle
import com.example.data.CornerRadiusStyle
import com.example.data.FontScalePreset
import com.example.data.ScanDepth
import com.example.data.ThemeMode
import com.example.data.UserSettings
import com.example.ui.components.ButtonLabel
import com.example.ui.components.GuardButton
import com.example.ui.components.GuardIconButton
import com.example.ui.components.GuardOutlinedButton
import com.example.ui.components.GuardTextButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.ThemeStudioSection
import com.example.ui.theme.FullThemePreset
import com.example.ui.theme.LocalIntegrityColors
import java.util.Locale

private enum class SettingsCategory(val label: String) {
  ALL("All"),
  THEME("Theme"),
  NETWORK("Network & Backup"),
  SCANNER("Scanner"),
  HELP("Guides & About"),
}

@Composable
fun SettingsScreen(
  settings: UserSettings,
  hasCurrentScan: Boolean,
  onBack: () -> Unit,
  onSetThemeMode: (ThemeMode) -> Unit,
  onSetCustomAccent: (Long?) -> Unit,
  onSetCustomSecondary: (Long?) -> Unit = {},
  onSetCustomBackground: (Long?) -> Unit = {},
  onSetCustomSurface: (Long?) -> Unit = {},
  onSetCustomGradientEnd: (Long?) -> Unit = {},
  onSetBackgroundStyle: (BackgroundStyle) -> Unit = {},
  onSetCornerRadiusStyle: (CornerRadiusStyle) -> Unit = {},
  onSetCardBorderStyle: (CardBorderStyle) -> Unit = {},
  onSetSurfaceOpacity: (Float) -> Unit = {},
  onSetFontScalePreset: (FontScalePreset) -> Unit = {},
  onSetUiScale: (Float) -> Unit = {},
  onSetUseMonospaceHeaders: (Boolean) -> Unit = {},
  onApplyThemePreset: (FullThemePreset) -> Unit = {},
  onResetAllTheme: () -> Unit = {},
  onSetOfflineMode: (Boolean) -> Unit = {},
  onSetPerformanceMode: (com.example.data.PerformanceMode) -> Unit = {},
  onQuickFastOptimize: () -> Unit = {},
  onOpenWifiSettings: () -> Unit = {},
  onSetAutoScan: (Boolean) -> Unit,
  onSetScanDepth: (ScanDepth) -> Unit,
  onSetRescanPrompt: (Boolean) -> Unit,
  onSetIncludeSpecs: (Boolean) -> Unit,
  onSetRetentionLimit: (Int) -> Unit,
  onShareReport: (Boolean) -> Unit,
  onClearCache: () -> Unit,
  onResetChecklists: () -> Unit,
  onClearHistory: () -> Unit,
  onOpenBackup: () -> Unit = {},
  onOpenRestore: () -> Unit = {},
  onOpenRootGuide: () -> Unit = onOpenRestore,
  onReplayOnboarding: () -> Unit = {},
  initialCategoryName: String? = null,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val palette = LocalIntegrityColors.current
  var selectedCategory by remember(initialCategoryName) {
    mutableStateOf(
      SettingsCategory.entries.firstOrNull { it.name.equals(initialCategoryName, ignoreCase = true) }
        ?: SettingsCategory.ALL,
    )
  }
  var showClearHistoryDialog by remember { mutableStateOf(false) }
  var showModeGuide by remember { mutableStateOf(true) }

  Box(
    contentAlignment = Alignment.TopCenter,
    modifier = modifier.fillMaxSize(),
  ) {
    LazyColumn(
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 720.dp),
    ) {
      // Top bar with Back arrow
      item {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth(),
        ) {
          GuardIconButton(
            onClick = onBack,
            modifier = Modifier.testTag("settings_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = stringResource(R.string.cd_back),
              tint = MaterialTheme.colorScheme.onBackground,
            )
          }
          Spacer(modifier = Modifier.width(4.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(R.string.settings_title),
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = stringResource(R.string.settings_subtitle),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // Settings Category Tabs (All, Theme, Network & Backup, Scanner, Guides & About)
      item {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          SettingsCategory.entries.forEach { category ->
            val selected = selectedCategory == category
            FilterChip(
              selected = selected,
              onClick = { selectedCategory = category },
              leadingIcon = if (category == SettingsCategory.THEME) {
                {
                  Icon(
                    imageVector = Icons.Filled.Palette,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                }
              } else null,
              label = { Text(category.label, maxLines = 1, softWrap = false) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                selectedLeadingIconColor = MaterialTheme.colorScheme.primary,
              ),
              modifier = Modifier.testTag("settings_category_${category.name.lowercase(Locale.US)}"),
            )
          }
        }
      }

      // GitHub Self-Update & App Health Self-Check (Instantly visible at top of Settings)
      item {
        val context = androidx.compose.ui.platform.LocalContext.current
        val scope = androidx.compose.runtime.rememberCoroutineScope()
        val updater = remember { com.example.core.update.GitHubSelfUpdater(context) }
        var isCheckingUpdate by remember { mutableStateOf(false) }
        var releaseInfo by remember { mutableStateOf<com.example.core.update.GitHubReleaseInfo?>(null) }
        var updateError by remember { mutableStateOf<String?>(null) }
        var showUpdateDialog by remember { mutableStateOf(false) }

        var isRunningHealthCheck by remember { mutableStateOf(false) }
        var healthReport by remember { mutableStateOf<com.example.core.update.AppHealthReport?>(null) }
        var showHealthDialog by remember { mutableStateOf(false) }

        Surface(
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
          shape = MaterialTheme.shapes.large,
          border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.SystemUpdate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
              )
              Text(
                text = "GitHub Self-Update & App Health",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
              )
            }
            Text(
              text = "Check for automatic GitHub releases, inspect release notes, download APKs, and run deep self-diagnosis across local storage, database, keystore & RAG memory.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
              GuardOutlinedButton(
                onClick = {
                  scope.launch {
                    isCheckingUpdate = true
                    updateError = null
                    updater.checkForUpdates().fold(
                      onSuccess = { info ->
                        releaseInfo = info
                        showUpdateDialog = true
                      },
                      onFailure = { err ->
                        updateError = err.localizedMessage ?: "Update check failed"
                        showUpdateDialog = true
                      }
                    )
                    isCheckingUpdate = false
                  }
                },
                enabled = !isCheckingUpdate,
                modifier = Modifier.weight(1f).testTag("settings_check_update_button"),
              ) {
                if (isCheckingUpdate) {
                  androidx.compose.material3.CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(6.dp))
                }
                ButtonLabel("Check Updates")
              }

              GuardOutlinedButton(
                onClick = {
                  scope.launch {
                    isRunningHealthCheck = true
                    healthReport = updater.runSelfCheck()
                    showHealthDialog = true
                    isRunningHealthCheck = false
                  }
                },
                enabled = !isRunningHealthCheck,
                modifier = Modifier.weight(1f).testTag("settings_run_health_check_button"),
              ) {
                if (isRunningHealthCheck) {
                  androidx.compose.material3.CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(6.dp))
                }
                ButtonLabel("Self-Diagnosis")
              }
            }
          }
        }

        if (showUpdateDialog) {
          AlertDialog(
            onDismissRequest = { showUpdateDialog = false },
            title = { Text(if (releaseInfo != null) "GitHub Release: ${releaseInfo!!.tagName}" else "Update Check Result") },
            text = {
              Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                if (updateError != null) {
                  Text("Could not fetch release from GitHub:\n$updateError", color = palette.fail)
                } else if (releaseInfo != null) {
                  Text("Current version: v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodySmall)
                  Text("Latest tag: ${releaseInfo!!.tagName} (${if (releaseInfo!!.isNewer) "New update available!" else "You are up-to-date"})", fontWeight = FontWeight.Bold, color = if (releaseInfo!!.isNewer) palette.pass else MaterialTheme.colorScheme.onBackground)
                  HorizontalDivider(color = palette.cardBorder)
                  Text("Release Notes:", style = MaterialTheme.typography.labelMedium)
                  Text(releaseInfo!!.body, style = MaterialTheme.typography.bodySmall)
                }
              }
            },
            confirmButton = {
              if (releaseInfo?.apkDownloadUrl != null) {
                GuardTextButton(onClick = {
                  showUpdateDialog = false
                  val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(releaseInfo!!.apkDownloadUrl))
                  runCatching { context.startActivity(intent) }
                }) {
                  ButtonLabel("Download APK")
                }
              }
            },
            dismissButton = {
              GuardTextButton(onClick = { showUpdateDialog = false }) {
                ButtonLabel("Close")
              }
            },
          )
        }

        if (showHealthDialog && healthReport != null) {
          AlertDialog(
            onDismissRequest = { showHealthDialog = false },
            title = { Text("App Health & Self-Diagnosis Report") },
            text = {
              Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text("Overall Status: ${healthReport!!.overallStatus.name}", fontWeight = FontWeight.Bold, color = when(healthReport!!.overallStatus) {
                  com.example.core.update.HealthStatus.PASS -> palette.pass
                  com.example.core.update.HealthStatus.WARN -> palette.warn
                  com.example.core.update.HealthStatus.FAIL -> palette.fail
                })
                HorizontalDivider(color = palette.cardBorder)
                healthReport!!.checks.forEach { check ->
                  Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Text("•", fontWeight = FontWeight.Bold)
                    Column(modifier = Modifier.weight(1f)) {
                      Text(check.componentName, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                      Text(check.detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                  }
                }
              }
            },
            confirmButton = {
              GuardTextButton(onClick = { showHealthDialog = false }) {
                ButtonLabel("Done")
              }
            },
          )
        }
      }

      // Performance Mode Switcher Card (moved off Home page into Settings)
      if (selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.NETWORK) {
      item {
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainer,
          shape = MaterialTheme.shapes.large,
          border = BorderStroke(1.dp, palette.cardBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                  imageVector = Icons.Filled.Bolt,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                  Text(
                    text = "Performance Mode",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = settings.performanceMode.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            ) {
              com.example.data.PerformanceMode.entries.forEach { mode ->
                FilterChip(
                  selected = settings.performanceMode == mode,
                  onClick = { onSetPerformanceMode(mode) },
                  label = { Text(mode.label, maxLines = 1, softWrap = false) },
                  colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                  ),
                  modifier = Modifier.testTag("settings_perf_mode_${mode.name.lowercase(Locale.US)}"),
                )
              }
            }
            GuardOutlinedButton(
              onClick = onQuickFastOptimize,
              modifier = Modifier.fillMaxWidth().testTag("settings_quick_boost_button"),
            ) {
              Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              ButtonLabel("Run Fast Boost")
            }
          }
        }
      }
      }

      // Offline Mode Card (cuts all outbound network calls inside this app)
      if (selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.NETWORK) {
      item {
        Surface(
          color = if (settings.offlineMode) palette.warnContainer.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surfaceContainer,
          shape = MaterialTheme.shapes.large,
          border = BorderStroke(1.dp, if (settings.offlineMode) palette.warn else palette.cardBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier
                .fillMaxWidth()
                .clickable { onSetOfflineMode(!settings.offlineMode) },
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .size(40.dp)
                  .clip(CircleShape)
                  .background(if (settings.offlineMode) palette.warnContainer else palette.passContainer),
              ) {
                Icon(
                  imageVector = if (settings.offlineMode) Icons.Filled.WifiOff else Icons.Filled.Wifi,
                  contentDescription = if (settings.offlineMode) "Offline Mode enabled" else "Online",
                  tint = if (settings.offlineMode) palette.warn else palette.pass,
                  modifier = Modifier.size(20.dp),
                )
              }
              Spacer(modifier = Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Offline Mode (Cut App Network)",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = if (settings.offlineMode) "ON — ping tests and external links are blocked inside this app" else "OFF — app can run ping tests and open links you tap",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Spacer(modifier = Modifier.width(8.dp))
              Switch(
                checked = settings.offlineMode,
                onCheckedChange = onSetOfflineMode,
                modifier = Modifier.testTag("toggle_offline_mode"),
              )
            }
            Text(
              text = "Android blocks non-root apps from flipping your phone's Wi-Fi radio directly. This switch cuts all outbound network access inside DeviceGuard - APK Builder. Use the button below to also disconnect system Wi-Fi.",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            GuardOutlinedButton(
              onClick = onOpenWifiSettings,
              modifier = Modifier.fillMaxWidth().testTag("open_wifi_settings_button"),
            ) {
              Icon(Icons.Filled.WifiOff, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              ButtonLabel("Open Android Wi-Fi Settings")
            }
          }
        }
      }

      // Local Backup Entry Card
      item {
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainer,
          shape = MaterialTheme.shapes.large,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
          modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenBackup)
            .testTag("settings_open_backup_card"),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            ) {
              Icon(
                imageVector = Icons.Filled.FolderZip,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
              )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Backup & Cloud Sync",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = "Local ZIP archives + optional GitHub Gist/Repo, WebDAV, Supabase & Custom HTTPS sync",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            GuardTextButton(onClick = onOpenBackup) {
              ButtonLabel(text = "Open")
            }
          }
        }
      }
      } // end NETWORK category

      // Dedicated Theme Category & Full Theme Studio
      if (selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.THEME) {
      item {
        SectionHeader(
          eyebrow = "Theme Category",
          title = "Theme",
        )
      }
      item {
        ThemeStudioSection(
          settings = settings,
          onSetThemeMode = onSetThemeMode,
          onSetCustomAccent = onSetCustomAccent,
          onSetCustomSecondary = onSetCustomSecondary,
          onSetCustomBackground = onSetCustomBackground,
          onSetCustomSurface = onSetCustomSurface,
          onSetCustomGradientEnd = onSetCustomGradientEnd,
          onSetBackgroundStyle = onSetBackgroundStyle,
          onSetCornerRadiusStyle = onSetCornerRadiusStyle,
          onSetCardBorderStyle = onSetCardBorderStyle,
          onSetSurfaceOpacity = onSetSurfaceOpacity,
          onSetFontScalePreset = onSetFontScalePreset,
          onSetUiScale = onSetUiScale,
          onSetUseMonospaceHeaders = onSetUseMonospaceHeaders,
          onApplyPreset = onApplyThemePreset,
          onResetAllTheme = onResetAllTheme,
        )
      }
      } // end THEME category

      // Scanner Preferences
      if (selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.SCANNER) {
      item {
        SectionHeader(
          eyebrow = "Diagnostics Behavior",
          title = stringResource(R.string.settings_scanner),
        )
      }

      item {
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainer,
          shape = MaterialTheme.shapes.large,
          border = BorderStroke(1.dp, palette.cardBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            SettingToggleRow(
              title = stringResource(R.string.settings_auto_scan),
              subtitle = stringResource(R.string.settings_auto_scan_sub),
              checked = settings.autoScanOnLaunch,
              onCheckedChange = onSetAutoScan,
              testTag = "toggle_auto_scan",
            )
            HorizontalDivider(color = palette.cardBorder, modifier = Modifier.padding(vertical = 10.dp))
            SettingToggleRow(
              title = stringResource(R.string.settings_rescan_prompt),
              subtitle = stringResource(R.string.settings_rescan_prompt_sub),
              checked = settings.autoRescanPrompt,
              onCheckedChange = onSetRescanPrompt,
              testTag = "toggle_rescan_prompt",
            )
            HorizontalDivider(color = palette.cardBorder, modifier = Modifier.padding(vertical = 10.dp))
            Text(
              text = stringResource(R.string.settings_scan_depth),
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = settings.scanDepth.description,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
              ScanDepth.entries.forEach { depth ->
                FilterChip(
                  selected = settings.scanDepth == depth,
                  onClick = { onSetScanDepth(depth) },
                  label = { Text(depth.label, style = MaterialTheme.typography.labelMedium) },
                  colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                  ),
                  modifier = Modifier
                    .weight(1f)
                    .testTag("scan_depth_${depth.name.lowercase()}"),
                )
              }
            }
          }
        }
      }

      // Reports & Data Section
      item {
        SectionHeader(
          eyebrow = "Privacy & Storage",
          title = stringResource(R.string.settings_reports),
        )
      }

      item {
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainer,
          shape = MaterialTheme.shapes.large,
          border = BorderStroke(1.dp, palette.cardBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            SettingToggleRow(
              title = stringResource(R.string.settings_include_specs),
              subtitle = stringResource(R.string.settings_include_specs_sub),
              checked = settings.includeSpecsInReport,
              onCheckedChange = onSetIncludeSpecs,
              testTag = "toggle_include_specs",
            )
            HorizontalDivider(color = palette.cardBorder, modifier = Modifier.padding(vertical = 10.dp))
            Text(
              text = stringResource(R.string.settings_retention),
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
              listOf(25 to "25", 50 to "50", 100 to "100", 0 to "All").forEach { (limit, label) ->
                FilterChip(
                  selected = settings.historyRetentionLimit == limit,
                  onClick = { onSetRetentionLimit(limit) },
                  label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                  colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                  ),
                  modifier = Modifier.weight(1f),
                )
              }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
              GuardOutlinedButton(
                onClick = { onShareReport(false) },
                enabled = hasCurrentScan,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f),
              ) {
                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                ButtonLabel("Text")
              }
              GuardOutlinedButton(
                onClick = { onShareReport(true) },
                enabled = hasCurrentScan,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f),
              ) {
                ButtonLabel("JSON")
              }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
              GuardOutlinedButton(
                onClick = onClearCache,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f),
              ) {
                Icon(Icons.Filled.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                ButtonLabel("Clean")
              }
              GuardOutlinedButton(
                onClick = onResetChecklists,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f),
              ) {
                ButtonLabel("Reset Lists")
              }
            }
            Spacer(modifier = Modifier.height(8.dp))
            GuardOutlinedButton(
              onClick = { showClearHistoryDialog = true },
              border = BorderStroke(1.dp, palette.fail.copy(alpha = 0.5f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Icon(
                imageVector = Icons.Filled.DeleteSweep,
                contentDescription = null,
                tint = palette.fail,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              ButtonLabel("Clear Scan History", color = palette.fail)
            }
          }
        }
      }
      } // end SCANNER category

      // Switches & Modes Guide
      if (selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.HELP) {
      item {
        SectionHeader(
          eyebrow = "Plain-English Help",
          title = "Switches & Modes Guide",
        )
      }
      item {
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainer,
          shape = MaterialTheme.shapes.large,
          border = BorderStroke(1.dp, palette.cardBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable { showModeGuide = !showModeGuide }
                .padding(vertical = 4.dp),
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "What every switch & mode actually does",
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                  text = "Battery, privacy, display & speed trade-offs explained",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Icon(
                imageVector = if (showModeGuide) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = if (showModeGuide) "Collapse guide" else "Expand guide",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            AnimatedVisibility(visible = showModeGuide) {
              Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(top = 12.dp),
              ) {
                ModeGuideRow(
                  title = "Offline Mode",
                  body = "Blocks all outbound network calls made by this app (gaming ping tests, external browser links, and optional Online AI boost). All scanners, device care, local AI neural RAG, app builder, VMs, and ZIP backups still work 100%.",
                )
                ModeGuideRow(
                  title = "Eco Max Mode",
                  body = "Locks the display refresh cap to 60Hz, suppresses ambient glows and heavy animations, turns off Sustained Performance boost, and trims memory caches for maximum battery endurance.",
                )
                ModeGuideRow(
                  title = "Balanced Mode",
                  body = "Adaptive display refresh rate, standard Material 3 animations, and balanced CPU/GPU power behavior for everyday use.",
                )
                ModeGuideRow(
                  title = "Turbo UI Mode",
                  body = "Disables multi-layer Canvas glows and transition overhead while preserving high-Hz scrolling smoothness so navigation feels crisp and responsive.",
                )
                ModeGuideRow(
                  title = "Esports Pro Mode",
                  body = "Unlocks the display's maximum supported refresh rate (90–144Hz), activates Android Sustained Performance Mode (API 24+), prevents screen sleep, and pairs with Thermal Guard.",
                )
                ModeGuideRow(
                  title = "Android Sustained Performance Mode & Thermal Guard",
                  body = "Sustained Performance uses Android's hardware window hint to keep CPU/GPU clocks steady over long sessions. Auto Thermal Guard steps peak Hz down if battery temperature hits 41°C+ or Android reports moderate/severe thermal status.",
                )
                ModeGuideRow(
                  title = "Refresh Rate Target, Lean GPU & Coil Heap Trim",
                  body = "Refresh Rate Target lets you lock 60Hz, 90Hz, 120Hz, 144Hz, or Auto Max from your phone's supported display modes. Coil Heap Trim flushes decoded bitmap caches and compacts Dalvik memory whenever you run an optimizer profile.",
                )
                ModeGuideRow(
                  title = "Auto-Scan on Launch & Auto Re-Scan Prompt",
                  body = "Auto-Scan runs a fresh device check as soon as you open the app (turn off for instant startup). Auto Re-Scan Prompt reminds you to re-check after returning from Android Settings or uninstalling an app.",
                )
                ModeGuideRow(
                  title = "Scan Depth (Standard vs Deep)",
                  body = "Standard runs 14 quick root, bootloader, and keystore checks. Deep adds 10 extra checks (encryption, VPN, biometrics, thermal status, and microG health) — takes a fraction of a second longer.",
                )
                ModeGuideRow(
                  title = "Include Device Specs & Retention Limit",
                  body = "Include Device Specs adds model, Android version, and security patch to shared/exported reports (turn off for extra privacy). Retention Limit automatically trims older local scan logs so storage stays tiny (All keeps everything).",
                )
                ModeGuideRow(
                  title = "Theme Mode & Custom Accent Color",
                  body = "System follows your phone's dark/light setting. Dark saves battery on OLED screens. Light maximizes outdoor readability. Custom Accent recolors buttons, chips, and highlights live across every screen.",
                )
              }
            }
          }
        }
      }

      // About Card
      item {
        SectionHeader(
          eyebrow = "App Info",
          title = stringResource(R.string.settings_about),
        )
      }
      item {
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainer,
          shape = MaterialTheme.shapes.large,
          border = BorderStroke(1.dp, palette.cardBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .size(40.dp)
                  .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(10.dp)),
              ) {
                Icon(
                  imageVector = Icons.Filled.Shield,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(22.dp),
                )
              }
              Spacer(modifier = Modifier.width(12.dp))
              Column {
                Text(
                  text = "DeviceGuard - APK Builder v${BuildConfig.VERSION_NAME}",
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                  text = BuildConfig.APPLICATION_ID,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
              text = "Runs locally on your device with optional user-owned GitHub, WebDAV, Supabase, or Custom HTTPS cloud sync. Zero Firebase, zero analytics, and zero ads.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(12.dp))
            GuardOutlinedButton(
              onClick = onReplayOnboarding,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_replay_tour_button"),
            ) {
              ButtonLabel("Replay Welcome Tour & Intro")
            }
          }
        }
      }

      // Rooting & Bootloader Unlocking Master Guide launcher
      item {
        Surface(
          color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.40f),
          shape = MaterialTheme.shapes.large,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .size(40.dp)
                  .background(MaterialTheme.colorScheme.tertiary, RoundedCornerShape(10.dp)),
              ) {
                Icon(
                  imageVector = Icons.Filled.Build,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onTertiary,
                  modifier = Modifier.size(22.dp),
                )
              }
              Spacer(modifier = Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Rooting & Bootloader Master Guide",
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onBackground,
                  fontWeight = FontWeight.Bold,
                )
                Text(
                  text = "Why root, safe fastboot unlocking, Magisk boot.img patching & Play Integrity fixes",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Spacer(modifier = Modifier.height(12.dp))
            GuardButton(
              onClick = onOpenRootGuide,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_open_root_guide_button"),
            ) {
              Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              ButtonLabel("Open Rooting & Bootloader Guide")
            }
          }
        }
      }

      // GitHub Self-Update & App Health Self-Check Section
      item {
        val context = androidx.compose.ui.platform.LocalContext.current
        val scope = androidx.compose.runtime.rememberCoroutineScope()
        val updater = remember { com.example.core.update.GitHubSelfUpdater(context) }
        var isCheckingUpdate by remember { mutableStateOf(false) }
        var releaseInfo by remember { mutableStateOf<com.example.core.update.GitHubReleaseInfo?>(null) }
        var updateError by remember { mutableStateOf<String?>(null) }
        var showUpdateDialog by remember { mutableStateOf(false) }

        var isRunningHealthCheck by remember { mutableStateOf(false) }
        var healthReport by remember { mutableStateOf<com.example.core.update.AppHealthReport?>(null) }
        var showHealthDialog by remember { mutableStateOf(false) }

        Surface(
          color = MaterialTheme.colorScheme.surfaceContainer,
          shape = MaterialTheme.shapes.large,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
              text = "GitHub Self-Update & App Health",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = "Check for automatic GitHub updates, inspect release notes, and run deep self-diagnosis across local storage, database, keystore & RAG memory.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
              GuardOutlinedButton(
                onClick = {
                  scope.launch {
                    isCheckingUpdate = true
                    updateError = null
                    updater.checkForUpdates().fold(
                      onSuccess = { info ->
                        releaseInfo = info
                        showUpdateDialog = true
                      },
                      onFailure = { err ->
                        updateError = err.localizedMessage ?: "Update check failed"
                        showUpdateDialog = true
                      }
                    )
                    isCheckingUpdate = false
                  }
                },
                enabled = !isCheckingUpdate,
                modifier = Modifier.weight(1f).testTag("settings_check_update_button"),
              ) {
                if (isCheckingUpdate) {
                  androidx.compose.material3.CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(6.dp))
                }
                ButtonLabel("Check Updates")
              }

              GuardOutlinedButton(
                onClick = {
                  scope.launch {
                    isRunningHealthCheck = true
                    healthReport = updater.runSelfCheck()
                    showHealthDialog = true
                    isRunningHealthCheck = false
                  }
                },
                enabled = !isRunningHealthCheck,
                modifier = Modifier.weight(1f).testTag("settings_run_health_check_button"),
              ) {
                if (isRunningHealthCheck) {
                  androidx.compose.material3.CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(6.dp))
                }
                ButtonLabel("Self-Diagnosis")
              }
            }
          }
        }

        if (showUpdateDialog) {
          AlertDialog(
            onDismissRequest = { showUpdateDialog = false },
            title = { Text(if (releaseInfo != null) "GitHub Release: ${releaseInfo!!.tagName}" else "Update Check Result") },
            text = {
              Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                if (updateError != null) {
                  Text("Could not fetch release from GitHub:\n$updateError", color = palette.fail)
                } else if (releaseInfo != null) {
                  Text("Current version: v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodySmall)
                  Text("Latest tag: ${releaseInfo!!.tagName} (${if (releaseInfo!!.isNewer) "New update available!" else "You are up-to-date"})", fontWeight = FontWeight.Bold, color = if (releaseInfo!!.isNewer) palette.pass else MaterialTheme.colorScheme.onBackground)
                  HorizontalDivider(color = palette.cardBorder)
                  Text("Release Notes:", style = MaterialTheme.typography.labelMedium)
                  Text(releaseInfo!!.body, style = MaterialTheme.typography.bodySmall)
                }
              }
            },
            confirmButton = {
              if (releaseInfo?.apkDownloadUrl != null) {
                GuardTextButton(onClick = {
                  showUpdateDialog = false
                  val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(releaseInfo!!.apkDownloadUrl))
                  runCatching { context.startActivity(intent) }
                }) {
                  ButtonLabel("Download APK")
                }
              }
            },
            dismissButton = {
              GuardTextButton(onClick = { showUpdateDialog = false }) {
                ButtonLabel("Close")
              }
            },
          )
        }

        if (showHealthDialog && healthReport != null) {
          AlertDialog(
            onDismissRequest = { showHealthDialog = false },
            title = { Text("App Health & Self-Diagnosis Report") },
            text = {
              Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text("Overall Status: ${healthReport!!.overallStatus.name}", fontWeight = FontWeight.Bold, color = when(healthReport!!.overallStatus) {
                  com.example.core.update.HealthStatus.PASS -> palette.pass
                  com.example.core.update.HealthStatus.WARN -> palette.warn
                  com.example.core.update.HealthStatus.FAIL -> palette.fail
                })
                HorizontalDivider(color = palette.cardBorder)
                healthReport!!.checks.forEach { check ->
                  Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Text("•", fontWeight = FontWeight.Bold)
                    Column(modifier = Modifier.weight(1f)) {
                      Text(check.componentName, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                      Text(check.detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                  }
                }
              }
            },
            confirmButton = {
              GuardTextButton(onClick = { showHealthDialog = false }) {
                ButtonLabel("Done")
              }
            },
          )
        }
      }
      } // end HELP category

      item { Spacer(modifier = Modifier.height(16.dp)) }
    }
  }

  if (showClearHistoryDialog) {
    AlertDialog(
      onDismissRequest = { showClearHistoryDialog = false },
      title = { Text(stringResource(R.string.dialog_clear_title)) },
      text = { Text(stringResource(R.string.dialog_clear_body)) },
      confirmButton = {
        GuardTextButton(
          onClick = {
            showClearHistoryDialog = false
            onClearHistory()
          },
        ) {
          ButtonLabel(stringResource(R.string.dialog_confirm_clear), color = palette.fail)
        }
      },
      dismissButton = {
        GuardTextButton(onClick = { showClearHistoryDialog = false }) {
          ButtonLabel(stringResource(R.string.dialog_cancel))
        }
      },
    )
  }
}

@Composable
private fun SettingToggleRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
    modifier = Modifier
      .fillMaxWidth()
      .clickable { onCheckedChange(!checked) }
      .padding(vertical = 2.dp),
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Spacer(modifier = Modifier.width(12.dp))
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.testTag(testTag),
    )
  }
}

@Composable
private fun ModeGuideRow(
  title: String,
  body: String,
) {
  Column(modifier = Modifier.fillMaxWidth()) {
    Text(
      text = title,
      style = MaterialTheme.typography.labelLarge,
      fontWeight = FontWeight.SemiBold,
      color = MaterialTheme.colorScheme.primary,
    )
    Text(
      text = body,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}
