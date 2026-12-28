package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.model.CheckCategory
import com.example.core.model.CheckStatus
import com.example.core.model.DeviceProfile
import com.example.core.model.IntegrityCheckResult
import com.example.core.model.OverallVerdict
import com.example.ui.CheckFilter
import com.example.ui.IntegrityUiState
import com.example.ui.components.ButtonLabel
import com.example.ui.components.GuardButton
import com.example.ui.components.GuardIconButton
import com.example.ui.components.GuardOutlinedButton
import com.example.ui.components.IntegrityGaugeRing
import com.example.ui.components.QuickFinderDialog
import com.example.ui.components.QuickFinderTarget
import com.example.ui.components.RescanPromptBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.verdictColor
import com.example.ui.theme.LocalIntegrityColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun VerifyScreen(
  uiState: IntegrityUiState,
  onRunScan: () -> Unit,
  onDismissRescanPrompt: () -> Unit,
  onOpenChecksWithFilter: (CheckFilter) -> Unit,
  onOpenRestore: () -> Unit,
  onOpenApps: () -> Unit = {},
  onOpenHistory: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenBackup: () -> Unit = {},
  onOpenSecurityLab: (com.example.ui.LabTab) -> Unit = {},
  onOpenAiStudio: (() -> Unit)? = null,
  onOpenAppBuilder: (() -> Unit)? = null,
  performanceMode: com.example.data.PerformanceMode = com.example.data.PerformanceMode.STANDARD,
  offlineMode: Boolean = false,
  onToggleOfflineMode: (Boolean) -> Unit = {},
  onCyclePerformanceMode: () -> Unit = {},
  onQuickFastOptimize: () -> Unit = {},
  onQuickFinderTarget: (QuickFinderTarget) -> Unit = {},
  onCopyDeviceSpecs: (String) -> Unit = {},
  resetTick: Int = 0,
  modifier: Modifier = Modifier,
) {
  val palette = LocalIntegrityColors.current
  val listState = rememberLazyListState()
  var showQuickFinder by remember { mutableStateOf(false) }
  LaunchedEffect(resetTick) {
    if (resetTick > 0) {
      showQuickFinder = false
      listState.scrollToItem(0)
    }
  }
  val fastHome = com.example.ui.theme.LocalFastHomeMode.current
  val scan = uiState.currentScan
  val progressFraction = uiState.scanProgress?.let {
    if (it.totalCount == 0) 0f else it.completedCount.toFloat() / it.totalCount.toFloat()
  } ?: 0f

  val accentGlow = if (uiState.isScanning) palette.info else verdictColor(scan?.verdict)

  Box(
    contentAlignment = Alignment.TopCenter,
    modifier = modifier
      .fillMaxSize()
      .then(
        if (fastHome) Modifier
        else Modifier.drawBehind {
          drawCircle(
            brush = Brush.radialGradient(
              colors = listOf(accentGlow.copy(alpha = 0.14f), Color.Transparent),
              center = Offset(size.width * 0.5f, size.height * 0.14f),
              radius = size.minDimension * 0.85f,
            ),
            center = Offset(size.width * 0.5f, size.height * 0.14f),
            radius = size.minDimension * 0.85f,
          )
        }
      ),
  ) {
    LazyColumn(
      state = listState,
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 720.dp),
    ) {
      // Brand Header
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .size(38.dp)
                .background(
                  color = MaterialTheme.colorScheme.primaryContainer,
                  shape = RoundedCornerShape(10.dp),
                ),
            ) {
              Icon(
                imageVector = Icons.Filled.Shield,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
              )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onBackground,
              )
              Text(
                text = stringResource(R.string.verify_tagline),
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          Row(verticalAlignment = Alignment.CenterVertically) {
            if (onOpenAiStudio != null) {
              GuardIconButton(
                onClick = onOpenAiStudio,
                modifier = Modifier.testTag("open_ai_button_verify"),
              ) {
                Icon(
                  imageVector = Icons.Filled.AutoAwesome,
                  contentDescription = "Open Offline Neural AI",
                  tint = MaterialTheme.colorScheme.secondary,
                )
              }
            }
            GuardIconButton(
              onClick = onOpenBackup,
              modifier = Modifier.testTag("open_backup_button_verify"),
            ) {
              Icon(
                imageVector = Icons.Filled.FolderZip,
                contentDescription = stringResource(R.string.nav_backup),
                tint = MaterialTheme.colorScheme.primary,
              )
            }
            GuardIconButton(
              onClick = onOpenHistory,
              modifier = Modifier.testTag("open_history_button_verify"),
            ) {
              Icon(
                imageVector = Icons.Filled.History,
                contentDescription = stringResource(R.string.nav_history),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            GuardIconButton(
              onClick = onOpenSettings,
              modifier = Modifier.testTag("open_settings_button_verify"),
            ) {
              Icon(
                imageVector = Icons.Filled.Settings,
                contentDescription = stringResource(R.string.cd_open_settings),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      // Rescan prompt after returning from System Settings / Uninstall
      item {
        AnimatedVisibility(
          visible = uiState.showRescanPrompt,
          enter = expandVertically() + fadeIn(),
          exit = shrinkVertically() + fadeOut(),
        ) {
          RescanPromptBanner(
            onRescan = onRunScan,
            onDismiss = onDismissRescanPrompt,
          )
        }
      }

      // Quick Finder Command Palette Strip
      item {
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainer,
          shape = MaterialTheme.shapes.medium,
          border = BorderStroke(1.dp, palette.cardBorder),
          modifier = Modifier
            .fillMaxWidth()
            .clickable { showQuickFinder = true }
            .testTag("home_quick_finder_bar"),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Search,
              contentDescription = "Open Quick Finder",
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = "Quick Finder: jump to any tool, AI mode, Hz, or theme…",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
              color = MaterialTheme.colorScheme.primaryContainer,
              shape = RoundedCornerShape(999.dp),
            ) {
              Text(
                text = "17 Tools",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
              )
            }
          }
        }
      }

      // Compact Performance Mode & 1-Tap Fast Boost Strip
      item {
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Surface(
            color = if (fastHome) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceContainer,
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, if (fastHome) MaterialTheme.colorScheme.primary else palette.cardBorder),
            modifier = Modifier
              .weight(1f)
              .clickable(onClick = onCyclePerformanceMode)
              .testTag("home_perf_mode_toggle"),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
              Icon(
                imageVector = if (performanceMode == com.example.data.PerformanceMode.GAMING) Icons.Filled.SportsEsports else Icons.Filled.Bolt,
                contentDescription = null,
                tint = if (fastHome) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "Mode: ${performanceMode.label}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, palette.cardBorder),
            modifier = Modifier
              .clickable(onClick = onQuickFastOptimize)
              .testTag("home_quick_boost_button"),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Bolt,
                contentDescription = null,
                tint = palette.pass,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text("Fast Boost", style = MaterialTheme.typography.labelLarge, color = palette.pass)
            }
          }
        }
      }

      // One-tap Offline Mode Cutoff Strip
      item {
        Surface(
          color = if (offlineMode) palette.warnContainer.copy(alpha = 0.4f) else MaterialTheme.colorScheme.surfaceContainer,
          shape = MaterialTheme.shapes.medium,
          border = BorderStroke(1.dp, if (offlineMode) palette.warn else palette.cardBorder),
          modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggleOfflineMode(!offlineMode) }
            .testTag("home_offline_mode_toggle"),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
          ) {
            Icon(
              imageVector = if (offlineMode) Icons.Filled.WifiOff else Icons.Filled.Wifi,
              contentDescription = if (offlineMode) "Offline Mode enabled" else "Online",
              tint = if (offlineMode) palette.warn else palette.pass,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = if (offlineMode) "Offline Mode: ON (App Network Blocked)" else "Offline Mode: OFF",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = if (offlineMode) "Ping tests & external links are blocked inside this app" else "Tap to cut all outbound network access inside this app",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Text(
              text = if (offlineMode) "OFFLINE" else "ONLINE",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = if (offlineMode) palette.warn else palette.pass,
            )
          }
        }
      }

      // Hero Gauge Card
      item {
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainer,
          shape = MaterialTheme.shapes.extraLarge,
          border = BorderStroke(1.dp, accentGlow.copy(alpha = 0.25f)),
          tonalElevation = 2.dp,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp),
          ) {
            IntegrityGaugeRing(
              score = scan?.score,
              verdict = scan?.verdict,
              isScanning = uiState.isScanning,
              progressFraction = progressFraction,
            )

            Spacer(modifier = Modifier.height(6.dp))

            val verdictLabel = when {
              uiState.isScanning -> "RUNNING LIVE DIAGNOSTICS"
              scan?.verdict == OverallVerdict.VERIFIED -> stringResource(R.string.verdict_verified)
              scan?.verdict == OverallVerdict.CAUTION -> stringResource(R.string.verdict_caution)
              scan?.verdict == OverallVerdict.COMPROMISED -> stringResource(R.string.verdict_compromised)
              else -> stringResource(R.string.verdict_pending)
            }

            val verdictSub = when {
              uiState.isScanning -> uiState.scanProgress?.currentCheckTitle ?: "Checking device signals…"
              scan?.verdict == OverallVerdict.VERIFIED -> stringResource(R.string.verdict_verified_sub)
              scan?.verdict == OverallVerdict.CAUTION -> stringResource(R.string.verdict_caution_sub)
              scan?.verdict == OverallVerdict.COMPROMISED -> stringResource(R.string.verdict_compromised_sub)
              else -> stringResource(R.string.verdict_pending_sub)
            }

            Surface(
              color = accentGlow.copy(alpha = 0.14f),
              shape = RoundedCornerShape(999.dp),
              border = BorderStroke(1.dp, accentGlow.copy(alpha = 0.4f)),
            ) {
              Text(
                text = verdictLabel,
                style = MaterialTheme.typography.labelMedium,
                color = accentGlow,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
              )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
              text = verdictSub,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )

            if (uiState.isScanning && uiState.scanProgress != null) {
              Spacer(modifier = Modifier.height(14.dp))
              LinearProgressIndicator(
                progress = { progressFraction },
                color = palette.info,
                trackColor = palette.gaugeTrack,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(6.dp)
                  .clip(RoundedCornerShape(999.dp)),
              )
              Spacer(modifier = Modifier.height(6.dp))
              Text(
                text = "Probe ${uiState.scanProgress.completedCount} of ${uiState.scanProgress.totalCount}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            if (scan != null && !uiState.isScanning) {
              Spacer(modifier = Modifier.height(16.dp))
              Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                MetricMiniBox(
                  label = "PASSED",
                  value = scan.passCount.toString(),
                  accent = palette.pass,
                  modifier = Modifier
                    .weight(1f)
                    .clickable { onOpenChecksWithFilter(CheckFilter.PASSED) },
                )
                MetricMiniBox(
                  label = "WARN",
                  value = scan.warnCount.toString(),
                  accent = palette.warn,
                  modifier = Modifier
                    .weight(1f)
                    .clickable { onOpenChecksWithFilter(CheckFilter.WARNINGS) },
                )
                MetricMiniBox(
                  label = "FAILED",
                  value = scan.failCount.toString(),
                  accent = palette.fail,
                  modifier = Modifier
                    .weight(1f)
                    .clickable { onOpenChecksWithFilter(CheckFilter.FAILED) },
                )
              }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Row(
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              GuardButton(
                onClick = onRunScan,
                enabled = !uiState.isScanning,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                  .weight(1f)
                  .height(50.dp)
                  .testTag("run_deep_scan_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.Radar,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                ButtonLabel(
                  text = when {
                    uiState.isScanning -> stringResource(R.string.action_scanning)
                    scan != null -> stringResource(R.string.action_rescan)
                    else -> stringResource(R.string.action_run_scan)
                  },
                )
              }

              if (scan != null && uiState.priorityIssues.isNotEmpty() && !uiState.isScanning) {
                GuardOutlinedButton(
                  onClick = onOpenRestore,
                  shape = MaterialTheme.shapes.medium,
                  border = BorderStroke(1.dp, accentGlow.copy(alpha = 0.55f)),
                  colors = ButtonDefaults.outlinedButtonColors(contentColor = accentGlow),
                  modifier = Modifier
                    .height(50.dp)
                    .testTag("hero_fix_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Build,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  ButtonLabel(text = "Fix", color = accentGlow)
                }
              }
            }
          }
        }
      }

      // Spotlight Studio: Full App Builder & APK Lab (ZIP -> APK)
      item {
        SectionHeader(
          eyebrow = "Build & Compile Pipeline",
          title = "App Builder & ZIP → APK Lab",
        )
      }

      item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          val openBuilderAction = onOpenAppBuilder ?: onOpenAiStudio
          if (openBuilderAction != null) {
            Surface(
              color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
              shape = MaterialTheme.shapes.large,
              border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
              modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = openBuilderAction)
                .testTag("verify_open_offline_ai_card"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(16.dp),
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .size(44.dp)
                    .background(MaterialTheme.colorScheme.primary, MaterialTheme.shapes.medium),
                ) {
                  Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = "Open AI App Builder",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(22.dp),
                  )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Text(
                      text = "AI Full App Builder",
                      style = MaterialTheme.typography.titleMedium,
                      fontWeight = FontWeight.Bold,
                      color = MaterialTheme.colorScheme.onBackground,
                    )
                    Surface(
                      color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                      shape = RoundedCornerShape(999.dp),
                    ) {
                      Text(
                        text = "AI → ZIP",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                      )
                    }
                  }
                  Spacer(modifier = Modifier.height(2.dp))
                  Text(
                    text = "Generate complete Gradle + Jetpack Compose project ZIPs offline (or optional online AI), plus virus analysis, code fixer & art synth.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                  contentDescription = "Launch App Builder",
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
          }

          Surface(
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)),
            modifier = Modifier
              .fillMaxWidth()
              .clickable { onOpenSecurityLab(com.example.ui.LabTab.ZIP_TO_APK) }
              .testTag("verify_open_zip_lab"),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(16.dp),
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .size(44.dp)
                  .background(MaterialTheme.colorScheme.secondary, MaterialTheme.shapes.medium),
              ) {
                Icon(
                  imageVector = Icons.Filled.FolderZip,
                  contentDescription = "Open APK Lab",
                  tint = MaterialTheme.colorScheme.onSecondary,
                  modifier = Modifier.size(22.dp),
                )
              }
              Spacer(modifier = Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Text(
                    text = "APK Lab (ZIP → APK)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                  )
                  Surface(
                    color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(999.dp),
                  ) {
                    Text(
                      text = "3 ENGINES",
                      style = MaterialTheme.typography.labelSmall,
                      fontWeight = FontWeight.Bold,
                      color = MaterialTheme.colorScheme.secondary,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                  }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                  text = "Extract .apk offline, compile source ZIPs via GitHub Actions in-app, or copy build-apk-local.sh & run zip2apk in VM terminal.",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Spacer(modifier = Modifier.width(8.dp))
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "Open APK Lab",
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(20.dp),
              )
            }
          }

          // Quick Utility Grid for Virus Scan, Apps & microG, Restore, and Cloud Backup
          Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Surface(
              color = MaterialTheme.colorScheme.surfaceContainer,
              shape = MaterialTheme.shapes.large,
              border = BorderStroke(1.dp, palette.cardBorder),
              modifier = Modifier
                .weight(1f)
                .clickable { onOpenSecurityLab(com.example.ui.LabTab.VIRUS_SCANNER) }
                .testTag("verify_open_virus_lab"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(12.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.BugReport,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text("Virus Scan", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  Text("Apps, APK & EICAR", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
              }
            }
            Surface(
              color = MaterialTheme.colorScheme.surfaceContainer,
              shape = MaterialTheme.shapes.large,
              border = BorderStroke(1.dp, palette.cardBorder),
              modifier = Modifier
                .weight(1f)
                .clickable(onClick = onOpenApps)
                .testTag("verify_open_apps"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(12.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.Apps,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.secondary,
                  modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text("Apps & microG", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  Text("Packages & ReVanced", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
              }
            }
          }

          Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Surface(
              color = MaterialTheme.colorScheme.surfaceContainer,
              shape = MaterialTheme.shapes.large,
              border = BorderStroke(1.dp, palette.cardBorder),
              modifier = Modifier
                .weight(1f)
                .clickable(onClick = onOpenRestore)
                .testTag("verify_open_restore"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(12.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.Build,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.tertiary,
                  modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text("Fix & Restore", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  Text("OEM & Keystore tools", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
              }
            }
            Surface(
              color = MaterialTheme.colorScheme.surfaceContainer,
              shape = MaterialTheme.shapes.large,
              border = BorderStroke(1.dp, palette.cardBorder),
              modifier = Modifier
                .weight(1f)
                .clickable(onClick = onOpenBackup)
                .testTag("verify_open_backup"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(12.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.CloudUpload,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text("Backup & Cloud", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  Text("ZIP, GitHub & WebDAV", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
              }
            }
          }
        }
      }

      // Security Pillars 2x2 Grid
      if (scan != null) {
        item {
          SectionHeader(
            eyebrow = "Diagnostics",
            title = stringResource(R.string.section_pillars),
            trailing = {
              Text(
                text = "${scan.checks.size} probes • ${scan.durationMs}ms",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            },
          )
        }

        item {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              PillarTile(
                title = "Root Signals",
                icon = Icons.Outlined.AdminPanelSettings,
                checks = scan.checks.filter { it.category == CheckCategory.ROOT },
                onClick = { onOpenChecksWithFilter(CheckFilter.ROOT) },
                modifier = Modifier
                  .weight(1f)
                  .testTag("pillar_root"),
              )
              PillarTile(
                title = "System Integrity",
                icon = Icons.Filled.Security,
                checks = scan.checks.filter { it.category == CheckCategory.SYSTEM },
                onClick = { onOpenChecksWithFilter(CheckFilter.SYSTEM) },
                modifier = Modifier
                  .weight(1f)
                  .testTag("pillar_system"),
              )
            }
            Row(
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              PillarTile(
                title = "Hardware Trust",
                icon = Icons.Filled.Memory,
                checks = scan.checks.filter { it.category == CheckCategory.HARDWARE },
                onClick = { onOpenChecksWithFilter(CheckFilter.HARDWARE) },
                modifier = Modifier
                  .weight(1f)
                  .testTag("pillar_hardware"),
              )
              PillarTile(
                title = "Device Hygiene",
                icon = Icons.Outlined.Tune,
                checks = scan.checks.filter { it.category == CheckCategory.HYGIENE },
                onClick = { onOpenChecksWithFilter(CheckFilter.HYGIENE) },
                modifier = Modifier
                  .weight(1f)
                  .testTag("pillar_hygiene"),
              )
            }
          }
        }

        // Priority Findings
        item {
          SectionHeader(
            eyebrow = "Action Queue",
            title = stringResource(R.string.section_priority_issues),
          )
        }

        item {
          val issues = uiState.priorityIssues
          if (issues.isEmpty()) {
            Surface(
              color = palette.passContainer.copy(alpha = 0.65f),
              shape = MaterialTheme.shapes.large,
              border = BorderStroke(1.dp, palette.pass.copy(alpha = 0.35f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(16.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.CheckCircle,
                  contentDescription = null,
                  tint = palette.pass,
                  modifier = Modifier.size(24.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                  text = stringResource(R.string.no_priority_issues),
                  style = MaterialTheme.typography.bodyMedium,
                  color = palette.onPassContainer,
                )
              }
            }
          } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              issues.take(4).forEach { issue ->
                PriorityIssueRow(
                  issue = issue,
                  onClick = onOpenRestore,
                )
              }
              if (issues.size > 4) {
                GuardOutlinedButton(
                  onClick = { onOpenChecksWithFilter(CheckFilter.ALL) },
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  ButtonLabel("View all ${issues.size} findings")
                  Spacer(modifier = Modifier.width(6.dp))
                  Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                }
              }
            }
          }
        }

        // Device Profile Card
        item {
          SectionHeader(
            eyebrow = "Hardware Specs",
            title = stringResource(R.string.section_device_profile),
          )
        }

        item {
          DeviceProfileCard(
            profile = scan.profile,
            onCopySpecs = {
              val summary = buildString {
                appendLine("DeviceGuard VM + AI — Hardware Snapshot")
                appendLine("Device: ${scan.profile.manufacturer} ${scan.profile.model} (${scan.profile.device})")
                appendLine("Android: ${scan.profile.androidVersion} (SDK ${scan.profile.sdkInt})")
                appendLine("Security Patch: ${scan.profile.securityPatch}")
                appendLine("Build: ${scan.profile.buildType} • ${scan.profile.buildTags}")
                appendLine("Verified Boot: ${scan.profile.verifiedBootState}")
                appendLine("Keystore: ${scan.profile.keystoreLevel}")
                appendLine("Hardware: ${scan.profile.hardware}")
              }
              onCopyDeviceSpecs(summary)
            },
          )
        }
      }

      item { Spacer(modifier = Modifier.height(12.dp)) }
    }

    if (showQuickFinder) {
      QuickFinderDialog(
        onDismiss = { showQuickFinder = false },
        onSelectTarget = onQuickFinderTarget,
      )
    }
  }
}

@Composable
private fun MetricMiniBox(
  label: String,
  value: String,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
    modifier = modifier.clip(MaterialTheme.shapes.medium),
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
    ) {
      Text(
        text = value,
        style = MaterialTheme.typography.headlineSmall,
        color = accent,
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun PillarTile(
  title: String,
  icon: ImageVector,
  checks: List<IntegrityCheckResult>,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalIntegrityColors.current
  val failCount = checks.count { it.status == CheckStatus.FAIL }
  val warnCount = checks.count { it.status == CheckStatus.WARN }
  val accent = when {
    failCount > 0 -> palette.fail
    warnCount > 0 -> palette.warn
    else -> palette.pass
  }
  val statusText = when {
    failCount > 0 -> "$failCount failed"
    warnCount > 0 -> "$warnCount warning"
    else -> "Clean"
  }

  Surface(
    color = MaterialTheme.colorScheme.surfaceContainer,
    shape = MaterialTheme.shapes.large,
    border = BorderStroke(1.dp, palette.cardBorder),
    modifier = modifier
      .clip(MaterialTheme.shapes.large)
      .clickable(onClick = onClick),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .size(34.dp)
            .background(accent.copy(alpha = 0.14f), RoundedCornerShape(9.dp)),
        ) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(18.dp),
          )
        }
        Box(
          modifier = Modifier
            .size(8.dp)
            .background(accent, CircleShape),
        )
      }
      Spacer(modifier = Modifier.height(12.dp))
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = "$statusText • ${checks.size} checks",
        style = MaterialTheme.typography.labelSmall,
        color = accent,
      )
    }
  }
}

@Composable
private fun PriorityIssueRow(
  issue: IntegrityCheckResult,
  onClick: () -> Unit,
) {
  val palette = LocalIntegrityColors.current
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainer,
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, palette.cardBorder),
    modifier = Modifier
      .fillMaxWidth()
      .clip(MaterialTheme.shapes.medium)
      .clickable(onClick = onClick),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(14.dp),
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          StatusPill(status = issue.status)
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = issue.category.label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = issue.title,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
          text = issue.summary,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Spacer(modifier = Modifier.width(8.dp))
      Icon(
        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
        contentDescription = "Open Fix and Restore",
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(18.dp),
      )
    }
  }
}

@Composable
private fun DeviceProfileCard(
  profile: DeviceProfile,
  onCopySpecs: () -> Unit = {},
) {
  val palette = LocalIntegrityColors.current
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainer,
    shape = MaterialTheme.shapes.large,
    border = BorderStroke(1.dp, palette.cardBorder),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
          Icon(
            imageVector = Icons.Outlined.PhoneAndroid,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "${profile.manufacturer} ${profile.model}",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        GuardIconButton(
          onClick = onCopySpecs,
          modifier = Modifier.testTag("copy_device_specs_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.ContentCopy,
            contentDescription = "Copy hardware snapshot",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
        }
      }
      Spacer(modifier = Modifier.height(10.dp))
      ProfileSpecRow("Android / API", "${profile.androidVersion} (SDK ${profile.sdkInt})")
      ProfileSpecRow("Security Patch", profile.securityPatch)
      ProfileSpecRow("Build", "${profile.buildType} • ${profile.buildTags}")
      ProfileSpecRow("Verified Boot", profile.verifiedBootState)
      ProfileSpecRow("Keystore Tier", profile.keystoreLevel)
      ProfileSpecRow("Environment", if (profile.isEmulator) "Virtual / Emulator" else "Physical Hardware")
      ProfileSpecRow("Hardware", "${profile.hardware} (${profile.device})")
    }
  }
}

@Composable
private fun ProfileSpecRow(label: String, value: String) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 4.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.width(12.dp))
    Text(
      text = value,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onBackground,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      textAlign = TextAlign.End,
      modifier = Modifier.weight(1f, fill = false),
    )
  }
}
