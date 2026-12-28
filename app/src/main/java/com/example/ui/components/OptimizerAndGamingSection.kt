package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeveloperMode
import androidx.compose.material.icons.filled.DisplaySettings
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.NetworkPing
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.optimizer.OptimizerActionReceipt
import com.example.core.optimizer.OptimizerProfile
import com.example.data.PerformanceMode
import com.example.data.UserSettings
import com.example.ui.OptimizerUiState
import com.example.ui.theme.LocalIntegrityColors

@Composable
fun OptimizerAndGamingSection(
  settings: UserSettings,
  optState: OptimizerUiState,
  onSelectPerformanceMode: (PerformanceMode) -> Unit,
  onToggleMaxRefresh: (Boolean) -> Unit,
  onToggleKeepAwake: (Boolean) -> Unit,
  onRunOptimization: (OptimizerProfile) -> Unit,
  onRunPingTest: () -> Unit,
  onOpenDnd: () -> Unit,
  onOpenDisplay: () -> Unit,
  onOpenDeveloperOptions: () -> Unit,
  onOpenBatterySaver: () -> Unit,
  onOpenWifi: () -> Unit,
  onCopySpeedCommands: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalIntegrityColors.current
  var selectedProfile by remember { mutableStateOf(OptimizerProfile.FAST) }

  Column(
    verticalArrangement = Arrangement.spacedBy(12.dp),
    modifier = modifier.fillMaxWidth(),
  ) {
    // 1. Multi-Profile Optimizer Card
    Surface(
      color = MaterialTheme.colorScheme.surfaceContainer,
      shape = MaterialTheme.shapes.large,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(38.dp)
              .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(10.dp)),
          ) {
            Icon(Icons.Filled.RocketLaunch, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          }
          Spacer(modifier = Modifier.width(10.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "SMART OPTIMIZER",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = "Choose an Optimization Profile",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onBackground,
            )
          }
        }

        // Scrollable profile chips: Fast, Regular, Gaming Boost, Deep Clean, Battery Saver
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        ) {
          OptimizerProfile.entries.forEach { profile ->
            val icon = profileIcon(profile)
            FilterChip(
              selected = selectedProfile == profile,
              onClick = { selectedProfile = profile },
              leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
              label = { Text(profile.label, style = MaterialTheme.typography.labelMedium) },
              modifier = Modifier.testTag("opt_profile_${profile.name.lowercase()}"),
            )
          }
        }

        Surface(
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
          shape = MaterialTheme.shapes.medium,
          border = BorderStroke(1.dp, palette.cardBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(12.dp),
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "${selectedProfile.label} (${selectedProfile.estimatedTime})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
              )
              Text(
                text = selectedProfile.tagline,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        if (optState.isOptimizing) {
          LinearProgressIndicator(
            progress = { optState.optimizeProgress },
            modifier = Modifier
              .fillMaxWidth()
              .height(6.dp)
              .clip(RoundedCornerShape(999.dp)),
          )
          Text(
            text = optState.optimizeStatus,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          GuardButton(
            onClick = { onRunOptimization(selectedProfile) },
            enabled = !optState.isOptimizing,
            modifier = Modifier
              .weight(1f)
              .testTag("opt_run_selected_button"),
          ) {
            if (optState.isOptimizing) {
              CircularProgressIndicator(strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              ButtonLabel("Optimizing…")
            } else {
              Icon(profileIcon(selectedProfile), contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              ButtonLabel("Run ${selectedProfile.label}")
            }
          }
          GuardOutlinedButton(
            onClick = {
              selectedProfile = OptimizerProfile.FAST
              onRunOptimization(OptimizerProfile.FAST)
            },
            enabled = !optState.isOptimizing,
            modifier = Modifier.testTag("opt_quick_fast_button"),
          ) {
            Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            ButtonLabel("1-Tap Fast")
          }
        }

        optState.lastReceipt?.let { receipt ->
          OptimizerReceiptCard(receipt)
        }
      }
    }

    // 2. Performance & Gaming Mode Card
    Surface(
      color = MaterialTheme.colorScheme.surfaceContainer,
      shape = MaterialTheme.shapes.large,
      border = BorderStroke(
        1.dp,
        if (settings.performanceMode == PerformanceMode.GAMING) palette.info.copy(alpha = 0.55f) else palette.cardBorder,
      ),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Filled.SportsEsports,
            contentDescription = null,
            tint = if (settings.performanceMode == PerformanceMode.GAMING) palette.info else MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(22.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "GAMING & HOME SPEED MODE",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.secondary,
            )
            Text(
              text = settings.performanceMode.label,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onBackground,
            )
          }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          PerformanceMode.entries.forEach { mode ->
            FilterChip(
              selected = settings.performanceMode == mode,
              onClick = { onSelectPerformanceMode(mode) },
              label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
              modifier = Modifier
                .weight(1f)
                .testTag("perf_mode_${mode.name.lowercase()}"),
            )
          }
        }

        Text(
          text = settings.performanceMode.subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // Hardware window toggles
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Unlock Max Refresh Rate (90–144Hz)", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
            Text("Requests your display's fastest mode when supported", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          Switch(
            checked = settings.preferMaxRefreshRate,
            onCheckedChange = onToggleMaxRefresh,
            modifier = Modifier.testTag("toggle_max_refresh"),
          )
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Keep Screen Awake in Gaming Mode", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
            Text("Prevents dimming or sleep while monitoring live stats", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          Switch(
            checked = settings.keepScreenAwakeInGaming,
            onCheckedChange = onToggleKeepAwake,
            modifier = Modifier.testTag("toggle_keep_awake"),
          )
        }

        // Live Gaming Ping Test
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
          shape = MaterialTheme.shapes.medium,
          border = BorderStroke(1.dp, palette.cardBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
          ) {
            Icon(Icons.Filled.NetworkPing, contentDescription = null, tint = palette.info, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text("Gaming Network Ping", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onBackground)
              Text(
                text = when {
                  optState.isPinging -> "Measuring round-trip latency…"
                  optState.pingFailed -> "Offline or unreachable"
                  optState.pingMs != null -> {
                    val quality = when {
                      optState.pingMs < 40 -> "Excellent"
                      optState.pingMs < 85 -> "Good"
                      else -> "High Lag"
                    }
                    "${optState.pingMs} ms • $quality"
                  }
                  else -> "Tap to test connection latency"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            GuardOutlinedButton(onClick = onRunPingTest, enabled = !optState.isPinging, modifier = Modifier.testTag("gaming_ping_button")) {
              ButtonLabel(if (optState.isPinging) "…" else "Ping")
            }
          }
        }

        // Quick Gaming & Home Speed Shortcuts
        Text("SYSTEM SPEED BOOST SHORTCUTS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          QuickChipTile("Do Not Disturb", Icons.Filled.DoNotDisturbOn, onOpenDnd, Modifier.weight(1f))
          QuickChipTile("Display / Hz", Icons.Filled.DisplaySettings, onOpenDisplay, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          QuickChipTile("Battery Saver", Icons.Filled.BatterySaver, onOpenBatterySaver, Modifier.weight(1f))
          QuickChipTile("Wi-Fi Settings", Icons.Filled.Wifi, onOpenWifi, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          QuickChipTile("Dev Anim Scale", Icons.Filled.DeveloperMode, onOpenDeveloperOptions, Modifier.weight(1f))
          QuickChipTile("Copy 0.5x ADB", Icons.Filled.ContentCopy, onCopySpeedCommands, Modifier.weight(1f))
        }
      }
    }
  }
}

@Composable
private fun OptimizerReceiptCard(receipt: OptimizerActionReceipt) {
  val palette = LocalIntegrityColors.current
  val freedKb = receipt.bytesFreed / 1024.0
  val freedStr = if (freedKb >= 1024.0) "%.1f MB".format(freedKb / 1024.0) else "%.0f KB".format(freedKb)

  Surface(
    color = palette.pass.copy(alpha = 0.08f),
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, palette.pass.copy(alpha = 0.35f)),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = palette.pass, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = "${receipt.profile.label} finished in ${receipt.durationMs}ms • Freed $freedStr",
          style = MaterialTheme.typography.labelLarge,
          color = palette.pass,
        )
      }
      val deltaPrefix = if (receipt.ramDeltaMb >= 0) "+" else ""
      Text(
        text = "RAM: ${receipt.ramBeforeMb} MB → ${receipt.ramAfterMb} MB ($deltaPrefix${receipt.ramDeltaMb} MB) • Temp: ${"%.1f".format(receipt.batteryTempC)}°C (${receipt.thermalLabel})",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onBackground,
      )
      receipt.stepsCompleted.forEach { step ->
        Text("• $step", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
      receipt.tips.forEach { tip ->
        Text("Tip: $tip", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
      }
    }
  }
}

@Composable
private fun QuickChipTile(
  label: String,
  icon: ImageVector,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalIntegrityColors.current
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, palette.cardBorder),
    modifier = modifier.clickable(onClick = onClick),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 11.dp),
    ) {
      Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
      Spacer(modifier = Modifier.width(6.dp))
      Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onBackground, maxLines = 1)
    }
  }
}

private fun profileIcon(profile: OptimizerProfile): ImageVector = when (profile) {
  OptimizerProfile.FAST -> Icons.Filled.Bolt
  OptimizerProfile.REGULAR -> Icons.Filled.Tune
  OptimizerProfile.GAMING -> Icons.Filled.SportsEsports
  OptimizerProfile.DEEP -> Icons.Filled.CleaningServices
  OptimizerProfile.BATTERY -> Icons.Filled.BatterySaver
}
