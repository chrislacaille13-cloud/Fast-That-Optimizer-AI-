package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.VpnLock
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.care.DeviceCareSnapshot
import com.example.core.optimizer.OptimizerProfile
import com.example.data.PerformanceMode
import com.example.data.UserSettings
import com.example.ui.CareShortcut
import com.example.ui.OptimizerUiState
import com.example.ui.components.BenchmarkAndFpsSection
import com.example.ui.components.ButtonLabel
import com.example.ui.components.GuardButton
import com.example.ui.components.GuardIconButton
import com.example.ui.components.GuardOutlinedButton
import com.example.ui.components.OptimizerAndGamingSection
import com.example.ui.components.SectionHeader
import com.example.ui.components.pressScale
import com.example.ui.theme.LocalIntegrityColors
import java.util.Locale

private fun formatBytes(bytes: Long): String {
  if (bytes <= 0L) return "0 B"
  val kb = bytes / 1024.0
  val mb = kb / 1024.0
  val gb = mb / 1024.0
  return when {
    gb >= 1.0 -> String.format(Locale.US, "%.1f GB", gb)
    mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
    else -> String.format(Locale.US, "%.0f KB", kb)
  }
}

private fun formatUptime(ms: Long): String {
  val totalMinutes = ms / 60_000L
  val days = totalMinutes / (60L * 24L)
  val hours = (totalMinutes / 60L) % 24L
  val mins = totalMinutes % 60L
  return when {
    days > 0 -> "${days}d ${hours}h ${mins}m"
    hours > 0 -> "${hours}h ${mins}m"
    else -> "${mins}m"
  }
}

@Composable
fun CareScreen(
  snapshot: DeviceCareSnapshot?,
  isRefreshing: Boolean,
  onRefresh: () -> Unit,
  onClearCache: () -> Unit,
  onOpenShortcut: (CareShortcut) -> Unit,
  onOpenSettings: () -> Unit,
  userSettings: UserSettings = UserSettings(),
  optState: OptimizerUiState = OptimizerUiState(),
  onSelectPerformanceMode: (PerformanceMode) -> Unit = {},
  onToggleMaxRefresh: (Boolean) -> Unit = {},
  onSelectRefreshCapHz: (Int) -> Unit = {},
  onToggleSustainedPerformance: (Boolean) -> Unit = {},
  onToggleReduceMotion: (Boolean) -> Unit = {},
  onToggleTrimMemory: (Boolean) -> Unit = {},
  onToggleThermalGuard: (Boolean) -> Unit = {},
  onToggleKeepAwake: (Boolean) -> Unit = {},
  onRunOptimization: (OptimizerProfile) -> Unit = {},
  onRunPingTest: () -> Unit = {},
  onOpenDnd: () -> Unit = {},
  onOpenDisplay: () -> Unit = {},
  onOpenDeveloperOptions: () -> Unit = {},
  onOpenBatterySaver: () -> Unit = {},
  onOpenWifi: () -> Unit = {},
  onCopySpeedCommands: () -> Unit = {},
  onToggleFpsMeter: () -> Unit = {},
  onFpsSample: (Float, Float) -> Unit = { _, _ -> },
  onRunBenchmark: () -> Unit = {},
  onBack: (() -> Unit)? = null,
  resetTick: Int = 0,
  modifier: Modifier = Modifier,
) {
  if (onBack != null) {
    BackHandler(onBack = onBack)
  }

  val palette = LocalIntegrityColors.current
  var showSensors by remember { mutableStateOf(false) }
  val listState = rememberLazyListState()

  LaunchedEffect(resetTick) {
    if (resetTick > 0) {
      showSensors = false
      listState.scrollToItem(0)
    }
  }

  Box(
    contentAlignment = Alignment.TopCenter,
    modifier = modifier.fillMaxSize(),
  ) {
    LazyColumn(
      state = listState,
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 720.dp),
    ) {
      // Header
      item {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth(),
        ) {
          if (onBack != null) {
            GuardIconButton(
              onClick = onBack,
              modifier = Modifier.testTag("care_back_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = MaterialTheme.colorScheme.onSurface,
              )
            }
            Spacer(modifier = Modifier.width(2.dp))
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "LIVE TELEMETRY",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.secondary,
            )
            Text(
              text = stringResource(R.string.care_title),
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = stringResource(R.string.care_subtitle),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          GuardIconButton(
            onClick = onRefresh,
            enabled = !isRefreshing,
            modifier = Modifier.testTag("care_refresh_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Refresh,
              contentDescription = stringResource(R.string.care_refresh),
              tint = MaterialTheme.colorScheme.primary,
            )
          }
          GuardIconButton(
            onClick = onOpenSettings,
            modifier = Modifier.testTag("open_settings_button_care"),
          ) {
            Icon(
              imageVector = Icons.Filled.Settings,
              contentDescription = stringResource(R.string.cd_open_settings),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // Smart Optimizer & Gaming Mode Suite
      item {
        OptimizerAndGamingSection(
          settings = userSettings,
          optState = optState,
          onSelectPerformanceMode = onSelectPerformanceMode,
          onToggleMaxRefresh = onToggleMaxRefresh,
          onSelectRefreshCapHz = onSelectRefreshCapHz,
          onToggleSustainedPerformance = onToggleSustainedPerformance,
          onToggleReduceMotion = onToggleReduceMotion,
          onToggleTrimMemory = onToggleTrimMemory,
          onToggleThermalGuard = onToggleThermalGuard,
          onToggleKeepAwake = onToggleKeepAwake,
          onRunOptimization = onRunOptimization,
          onRunPingTest = onRunPingTest,
          onOpenDnd = onOpenDnd,
          onOpenDisplay = onOpenDisplay,
          onOpenDeveloperOptions = onOpenDeveloperOptions,
          onOpenBatterySaver = onOpenBatterySaver,
          onOpenWifi = onOpenWifi,
          onCopySpeedCommands = onCopySpeedCommands,
        )
      }

      // Live FPS Monitor & Speed Benchmark Lab
      item {
        BenchmarkAndFpsSection(
          optState = optState,
          bestScore = userSettings.bestBenchmarkScore,
          onToggleFpsMeter = onToggleFpsMeter,
          onFpsSample = onFpsSample,
          onRunBenchmark = onRunBenchmark,
        )
      }

      if (snapshot == null) {
        item {
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = MaterialTheme.shapes.extraLarge,
            border = BorderStroke(1.dp, palette.cardBorder),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier.padding(32.dp),
            ) {
              Text(
                text = "Reading device sensors and telemetry…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      } else {
        // Hero Tri-Ring Overview Card
        item {
          val scoreColor = when {
            snapshot.overallCareScore >= 85 -> palette.pass
            snapshot.overallCareScore >= 65 -> palette.warn
            else -> palette.fail
          }
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = MaterialTheme.shapes.extraLarge,
            border = BorderStroke(1.dp, scoreColor.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(18.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column {
                  Text(
                    text = "CARE HEALTH INDEX",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Text(
                    text = "${snapshot.overallCareScore} / 100",
                    style = MaterialTheme.typography.headlineMedium,
                    color = scoreColor,
                  )
                }
                Surface(
                  color = scoreColor.copy(alpha = 0.14f),
                  shape = RoundedCornerShape(999.dp),
                  border = BorderStroke(1.dp, scoreColor.copy(alpha = 0.35f)),
                ) {
                  Text(
                    text = when {
                      snapshot.overallCareScore >= 85 -> "OPTIMAL"
                      snapshot.overallCareScore >= 65 -> "ATTENTION"
                      else -> "CRITICAL"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = scoreColor,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                  )
                }
              }

              Spacer(modifier = Modifier.height(18.dp))

              Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier.fillMaxWidth(),
              ) {
                val batColor = when {
                  snapshot.battery.levelPercent <= 15 -> palette.fail
                  snapshot.battery.isCharging -> palette.info
                  else -> palette.pass
                }
                val ramColor = when {
                  snapshot.memory.usedPercent >= 88 -> palette.fail
                  snapshot.memory.usedPercent >= 75 -> palette.warn
                  else -> MaterialTheme.colorScheme.primary
                }
                val stoColor = when {
                  snapshot.storage.usedPercent >= 88 -> palette.fail
                  snapshot.storage.usedPercent >= 75 -> palette.warn
                  else -> palette.info
                }
                MiniMetricRing("BATTERY", snapshot.battery.levelPercent, batColor)
                MiniMetricRing("RAM USED", snapshot.memory.usedPercent, ramColor)
                MiniMetricRing("STORAGE", snapshot.storage.usedPercent, stoColor)
              }
            }
          }
        }

        // Battery Health Card
        item {
          SectionHeader(
            eyebrow = "Power Diagnostics",
            title = stringResource(R.string.care_battery_section),
          )
        }
        item {
          val b = snapshot.battery
          val batAccent = when {
            b.healthLabel == "Good" && b.temperatureC < 40f -> palette.pass
            b.temperatureC >= 43f || b.healthLabel != "Good" -> palette.warn
            else -> palette.info
          }
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, palette.cardBorder),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(16.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                IconBox(
                  icon = if (b.isCharging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryStd,
                  accent = batAccent,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "${b.levelPercent}% • ${b.statusLabel}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                  )
                  Text(
                    text = "Health: ${b.healthLabel} • Source: ${b.plugLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                if (b.isPowerSaveMode) {
                  Surface(
                    color = palette.warnContainer,
                    shape = RoundedCornerShape(999.dp),
                  ) {
                    Text(
                      text = "SAVER",
                      style = MaterialTheme.typography.labelSmall,
                      color = palette.onWarnContainer,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                  }
                }
              }
              Spacer(modifier = Modifier.height(12.dp))
              val tempF = b.temperatureC * 9f / 5f + 32f
              CareSpecRow("Temperature", String.format(Locale.US, "%.1f°C / %.1f°F", b.temperatureC, tempF))
              CareSpecRow("Voltage", if (b.voltageMv > 0) "${b.voltageMv} mV" else "Unavailable")
              CareSpecRow("Chemistry", b.technology)
              CareSpecRow("Battery Opt. Bypass", if (b.isIgnoringOptimizations) "Allowed" else "Managed by OS")
              Spacer(modifier = Modifier.height(10.dp))
              GuardOutlinedButton(
                onClick = { onOpenShortcut(CareShortcut.BATTERY) },
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("care_open_battery_settings"),
              ) {
                ButtonLabel("Battery & Usage Settings")
              }
            }
          }
        }

        // Memory (RAM) Card
        item {
          SectionHeader(
            eyebrow = "Runtime Memory",
            title = stringResource(R.string.care_memory_section),
          )
        }
        item {
          val m = snapshot.memory
          val ramColor = if (m.isLowMemory || m.usedPercent >= 88) palette.fail else MaterialTheme.colorScheme.primary
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, palette.cardBorder),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(16.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                IconBox(icon = Icons.Filled.Memory, accent = ramColor)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "${formatBytes(m.usedBytes)} / ${formatBytes(m.totalBytes)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                  )
                  Text(
                    text = "${formatBytes(m.availableBytes)} free • App cache ${formatBytes(snapshot.runtime.appCacheBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              Spacer(modifier = Modifier.height(10.dp))
              LinearProgressIndicator(
                progress = { m.usedPercent / 100f },
                color = ramColor,
                trackColor = palette.gaugeTrack,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(8.dp)
                  .clip(RoundedCornerShape(999.dp)),
              )
              Spacer(modifier = Modifier.height(12.dp))
              Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                GuardButton(
                  onClick = onClearCache,
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                  modifier = Modifier
                    .weight(1f)
                    .testTag("care_clear_cache_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.CleaningServices,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  ButtonLabel("Clean Cache")
                }
                GuardOutlinedButton(
                  onClick = { onOpenShortcut(CareShortcut.APPS) },
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                  modifier = Modifier.weight(1f),
                ) {
                  ButtonLabel("System Apps")
                }
              }
            }
          }
        }

        // Storage Card
        item {
          SectionHeader(
            eyebrow = "Flash Partition",
            title = stringResource(R.string.care_storage_section),
          )
        }
        item {
          val s = snapshot.storage
          val stoColor = when {
            s.isLowSpace -> palette.fail
            s.usedPercent >= 75 -> palette.warn
            else -> palette.info
          }
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, palette.cardBorder),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(16.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                IconBox(icon = Icons.Filled.Storage, accent = stoColor)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "${formatBytes(s.usedBytes)} / ${formatBytes(s.totalBytes)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                  )
                  Text(
                    text = "${formatBytes(s.freeBytes)} available (${100 - s.usedPercent}% free)",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (s.isLowSpace) palette.fail else MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              Spacer(modifier = Modifier.height(10.dp))
              LinearProgressIndicator(
                progress = { s.usedPercent / 100f },
                color = stoColor,
                trackColor = palette.gaugeTrack,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(8.dp)
                  .clip(RoundedCornerShape(999.dp)),
              )
              Spacer(modifier = Modifier.height(12.dp))
              GuardOutlinedButton(
                onClick = { onOpenShortcut(CareShortcut.STORAGE) },
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("care_open_storage_settings"),
              ) {
                ButtonLabel("Storage Settings")
              }
            }
          }
        }

        // CPU, Uptime & Thermal Card
        item {
          SectionHeader(
            eyebrow = "Performance & Heat",
            title = stringResource(R.string.care_system_section),
          )
        }
        item {
          val r = snapshot.runtime
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, palette.cardBorder),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(16.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                IconBox(
                  icon = if (r.isThermallyThrottled) Icons.Filled.Thermostat else Icons.Filled.Speed,
                  accent = if (r.isThermallyThrottled) palette.warn else palette.pass,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Thermal: ${r.thermalStatus}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                  )
                  Text(
                    text = "Uptime: ${formatUptime(r.uptimeMillis)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              Spacer(modifier = Modifier.height(12.dp))
              CareSpecRow("CPU Cores", "${r.cpuCores} logical cores")
              CareSpecRow("Supported ABIs", r.supportedAbis.joinToString(", "))
              CareSpecRow("Display", r.screenResolution)
              CareSpecRow("Refresh Rate", String.format(Locale.US, "%.0f Hz", r.screenRefreshHz))
            }
          }
        }

        // Network & Privacy Posture Card
        item {
          SectionHeader(
            eyebrow = "Connectivity Security",
            title = stringResource(R.string.care_network_section),
          )
        }
        item {
          val n = snapshot.network
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, palette.cardBorder),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(16.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                IconBox(
                  icon = if (n.isVpnActive) Icons.Filled.VpnLock else Icons.Filled.Wifi,
                  accent = if (n.isVpnActive) palette.pass else palette.info,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = n.transportLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                  )
                  Text(
                    text = if (n.isVpnActive) "VPN tunnel active" else "No active VPN tunnel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              Spacer(modifier = Modifier.height(12.dp))
              CareSpecRow("Connection", if (n.isConnected) "Online" else "Offline")
              CareSpecRow("Metered Network", if (n.isMetered) "Yes" else "No")
              CareSpecRow("Private DNS Mode", n.privateDnsMode)
              Spacer(modifier = Modifier.height(10.dp))
              Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                GuardOutlinedButton(
                  onClick = { onOpenShortcut(CareShortcut.VPN) },
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                  modifier = Modifier.weight(1f),
                ) {
                  ButtonLabel("VPN")
                }
                GuardOutlinedButton(
                  onClick = { onOpenShortcut(CareShortcut.WIRELESS) },
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                  modifier = Modifier.weight(1f),
                ) {
                  ButtonLabel("Network")
                }
              }
            }
          }
        }

        // System Care Shortcuts Grid
        item {
          SectionHeader(
            eyebrow = "Quick Controls",
            title = stringResource(R.string.care_shortcuts_section),
          )
        }
        item {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
              ShortcutTile("Privacy", Icons.Filled.PrivacyTip, { onOpenShortcut(CareShortcut.PRIVACY) }, Modifier.weight(1f))
              ShortcutTile("Apps", Icons.Filled.Apps, { onOpenShortcut(CareShortcut.APPS) }, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
              ShortcutTile("Display", Icons.Filled.Brightness6, { onOpenShortcut(CareShortcut.DISPLAY) }, Modifier.weight(1f))
              ShortcutTile("Notifications", Icons.Filled.Notifications, { onOpenShortcut(CareShortcut.NOTIFICATIONS) }, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
              ShortcutTile("Accessibility", Icons.Filled.AccessibilityNew, { onOpenShortcut(CareShortcut.ACCESSIBILITY) }, Modifier.weight(1f))
              ShortcutTile("Date & Time", Icons.Filled.Schedule, { onOpenShortcut(CareShortcut.DATE_TIME) }, Modifier.weight(1f))
            }
          }
        }

        // Expandable Hardware Sensors Card
        item {
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, palette.cardBorder),
            modifier = Modifier
              .fillMaxWidth()
              .animateContentSize()
              .clip(MaterialTheme.shapes.large)
              .clickable { showSensors = !showSensors },
          ) {
            Column(modifier = Modifier.padding(16.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                IconBox(icon = Icons.Filled.Sensors, accent = MaterialTheme.colorScheme.secondary)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = stringResource(R.string.care_sensors_section),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                  )
                  Text(
                    text = "${snapshot.runtime.sensorCount} onboard hardware sensors detected",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Icon(
                  imageVector = if (showSensors) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              AnimatedVisibility(visible = showSensors) {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                  snapshot.runtime.sensorNames.forEach { name ->
                    Text(
                      text = "• $name",
                      style = MaterialTheme.typography.labelMedium,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.padding(vertical = 2.dp),
                    )
                  }
                }
              }
            }
          }
        }
      }

      item { Spacer(modifier = Modifier.height(12.dp)) }
    }
  }
}

@Composable
private fun MiniMetricRing(
  label: String,
  percent: Int,
  accent: Color,
) {
  val palette = LocalIntegrityColors.current
  val animatedSweep by animateFloatAsState(
    targetValue = (percent.coerceIn(0, 100) / 100f) * 360f,
    animationSpec = tween(durationMillis = 550),
    label = "careRingSweep",
  )

  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(86.dp)) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val stroke = 8.dp.toPx()
        val inset = stroke / 2f + 2.dp.toPx()
        val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
        val topLeft = Offset(inset, inset)
        drawArc(
          color = palette.gaugeTrack,
          startAngle = 0f,
          sweepAngle = 360f,
          useCenter = false,
          topLeft = topLeft,
          size = arcSize,
          style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        drawArc(
          color = accent,
          startAngle = -90f,
          sweepAngle = animatedSweep,
          useCenter = false,
          topLeft = topLeft,
          size = arcSize,
          style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
      }
      Text(
        text = "$percent%",
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
        fontWeight = FontWeight.Bold,
      )
    }
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun IconBox(icon: ImageVector, accent: Color) {
  Box(
    contentAlignment = Alignment.Center,
    modifier = Modifier
      .size(40.dp)
      .background(accent.copy(alpha = 0.14f), RoundedCornerShape(10.dp)),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = accent,
      modifier = Modifier.size(20.dp),
    )
  }
}

@Composable
private fun CareSpecRow(label: String, value: String) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 3.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onBackground,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun ShortcutTile(
  label: String,
  icon: ImageVector,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalIntegrityColors.current
  val interactionSource = remember { MutableInteractionSource() }
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainer,
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, palette.cardBorder),
    modifier = modifier
      .height(56.dp)
      .pressScale(interactionSource)
      .clip(MaterialTheme.shapes.medium)
      .clickable(
        interactionSource = interactionSource,
        indication = androidx.compose.material3.ripple(),
        onClick = onClick,
      ),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 14.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(20.dp),
      )
      Spacer(modifier = Modifier.width(10.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
