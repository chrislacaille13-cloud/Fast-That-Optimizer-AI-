package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SettingsBrightness
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.ScanDepth
import com.example.data.ThemeMode
import com.example.data.UserSettings
import com.example.ui.components.ButtonLabel
import com.example.ui.components.CustomColorPicker
import com.example.ui.components.GuardButton
import com.example.ui.components.GuardIconButton
import com.example.ui.components.GuardOutlinedButton
import com.example.ui.components.GuardTextButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.colorToHex
import com.example.ui.theme.AccentPresetSwatches
import com.example.ui.theme.LocalIntegrityColors
import com.example.ui.theme.contrastOnColor

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
  settings: UserSettings,
  hasCurrentScan: Boolean,
  onBack: () -> Unit,
  onSetThemeMode: (ThemeMode) -> Unit,
  onSetCustomAccent: (Long?) -> Unit,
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
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val palette = LocalIntegrityColors.current
  val activeAccent = settings.customAccentArgb?.let { Color(it.toInt()) } ?: MaterialTheme.colorScheme.primary
  var showCustomPicker by remember { mutableStateOf(true) }
  var showClearHistoryDialog by remember { mutableStateOf(false) }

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

      // Account & Cloud / Local Backup Entry Card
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
                imageVector = Icons.Filled.CloudUpload,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
              )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Google Account & Backup",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = "Save app to Google, back up phone folders, or export to Drive / OneDrive",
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

      // Live Theme Preview Card
      item {
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainer,
          shape = MaterialTheme.shapes.extraLarge,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .size(38.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(10.dp)),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Palette,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                  )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                  Text(
                    text = "LIVE THEME PREVIEW",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                  )
                  Text(
                    text = "${settings.themeMode.label} • ${colorToHex(activeAccent)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                  )
                }
              }
              if (settings.customAccentArgb != null) {
                GuardTextButton(
                  onClick = { onSetCustomAccent(null) },
                  modifier = Modifier.testTag("reset_theme_color_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(modifier = Modifier.width(4.dp))
                  ButtonLabel("Default")
                }
              }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              GuardButton(
                onClick = {},
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f),
              ) {
                ButtonLabel("Primary")
              }
              GuardOutlinedButton(
                onClick = {},
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f),
              ) {
                ButtonLabel("Outline", color = MaterialTheme.colorScheme.primary)
              }
            }
          }
        }
      }

      // Theme Mode & Color Section
      item {
        SectionHeader(
          eyebrow = "Personalization",
          title = stringResource(R.string.settings_appearance),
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
            Text(
              text = stringResource(R.string.settings_theme_mode),
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              ThemeMode.entries.forEach { mode ->
                val selected = settings.themeMode == mode
                val icon = when (mode) {
                  ThemeMode.SYSTEM -> Icons.Filled.SettingsBrightness
                  ThemeMode.DARK -> Icons.Filled.DarkMode
                  ThemeMode.LIGHT -> Icons.Filled.LightMode
                }
                FilterChip(
                  selected = selected,
                  onClick = { onSetThemeMode(mode) },
                  leadingIcon = {
                    Icon(
                      imageVector = icon,
                      contentDescription = null,
                      modifier = Modifier.size(16.dp),
                    )
                  },
                  label = { Text(mode.label, style = MaterialTheme.typography.labelMedium) },
                  colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedLeadingIconColor = MaterialTheme.colorScheme.primary,
                  ),
                  modifier = Modifier
                    .weight(1f)
                    .testTag("theme_mode_${mode.name.lowercase()}"),
                )
              }
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = palette.cardBorder)
            Spacer(modifier = Modifier.height(14.dp))

            Text(
              text = "Preset Accent Colors",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              AccentPresetSwatches.forEach { (name, color) ->
                val isSelected = activeAccent.toArgb() == color.toArgb() ||
                  (settings.customAccentArgb == null && name == "Emerald")
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(color)
                    .border(
                      width = if (isSelected) 3.dp else 1.dp,
                      color = if (isSelected) MaterialTheme.colorScheme.onBackground else Color.White.copy(alpha = 0.25f),
                      shape = CircleShape,
                    )
                    .clickable {
                      if (name == "Emerald" && settings.customAccentArgb == null) {
                        onSetCustomAccent(color.toArgb().toLong() and 0xFFFFFFFFL)
                      } else {
                        onSetCustomAccent(color.toArgb().toLong() and 0xFFFFFFFFL)
                      }
                    }
                    .testTag("preset_color_${name.lowercase().replace(' ', '_')}"),
                ) {
                  if (isSelected) {
                    Icon(
                      imageVector = Icons.Filled.Check,
                      contentDescription = "$name selected",
                      tint = contrastOnColor(color),
                      modifier = Modifier.size(20.dp),
                    )
                  }
                }
              }
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = palette.cardBorder)
            Spacer(modifier = Modifier.height(12.dp))

            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable { showCustomPicker = !showCustomPicker }
                .padding(vertical = 6.dp),
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  imageVector = Icons.Filled.ColorLens,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                  Text(
                    text = stringResource(R.string.settings_custom_color),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                  )
                  Text(
                    text = "Drag the spectrum or type any #HEX color",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              Text(
                text = if (showCustomPicker) "Hide" else "Open",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
              )
            }

            AnimatedVisibility(visible = showCustomPicker) {
              CustomColorPicker(
                currentColor = activeAccent,
                onColorSelected = { color ->
                  onSetCustomAccent(color.toArgb().toLong() and 0xFFFFFFFFL)
                },
                modifier = Modifier.padding(top = 12.dp),
              )
            }
          }
        }
      }

      // Scanner Preferences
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
                  text = "Fast-Test Optimizer (AI) v${BuildConfig.VERSION_NAME}",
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
              text = "All integrity verification, root detection, device care telemetry, and audit logs run strictly on-device. No analytics, no ads, and no cloud uploads.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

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
