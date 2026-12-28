package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Shop
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.example.R
import com.example.core.apps.AppSourceCategory
import com.example.core.apps.ManagedAppInfo
import com.example.core.apps.MicroGComponentStatus
import com.example.core.apps.MicroGOverview
import com.example.ui.components.ButtonLabel
import com.example.ui.components.GuardButton
import com.example.ui.components.GuardIconButton
import com.example.ui.components.GuardOutlinedButton
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalIntegrityColors
import java.util.Locale

private enum class AppsTabSection(val label: String) {
  INSTALLED("Installed"),
  PLAY_STORE("Play Store"),
  BUILT_IN("Built-in"),
  MICROG("microG-RE"),
}

private enum class AppSortMode(val label: String) {
  NAME("Name"),
  SIZE("Size"),
  SDK("Target SDK"),
}

private data class MicroGGuideItem(
  val id: String,
  val title: String,
  val subtitle: String,
  val details: String,
)

private val MicroGGuides = listOf(
  MicroGGuideItem(
    id = "guide_microg_re",
    title = "microG-RE (ReVanced GmsCore)",
    subtitle = "Lightweight side-by-side helper • No root needed",
    details = "Package: app.revanced.android.gms. Unlike full microG, microG-RE does NOT replace Google Play Services — it runs peacefully alongside it. Patched ReVanced apps connect to microG-RE for sign-in, watch history, subscriptions, and push notifications.\n\nQuick setup:\n1. Download the latest APK from official ReVanced/GmsCore GitHub releases.\n2. Install it (allow 'Install unknown apps' only for your browser/file manager).\n3. Set Battery to Unrestricted so Android doesn't kill notifications.\n4. Open microG-RE → Google Account → Sign in.",
  ),
  MicroGGuideItem(
    id = "guide_microg_full",
    title = "Full microG GmsCore (De-Googled ROMs)",
    subtitle = "Full Play Services replacement • Needs ROM support",
    details = "Package: com.google.android.gms (on LineageOS for microG, CalyxOS, /e/OS, etc.). Designed for phones without official Google Play Services. It requires OS-level Signature Spoofing so apps believe it is Google Play Services.\n\nNote: Do NOT install full microG over official Play Services on a stock phone — use microG-RE instead.",
  ),
  MicroGGuideItem(
    id = "guide_revanced_mgr",
    title = "ReVanced Manager & Patching Order",
    subtitle = "Pairs with microG-RE • Official GitHub tool",
    details = "Package: app.revanced.manager.flutter. ReVanced Manager patches compatible apps so they route Google requests to microG-RE (app.revanced.android.gms).\n\nRecommended order:\n1. Install microG-RE first and disable battery optimization.\n2. Sign in inside microG-RE Settings.\n3. Install ReVanced Manager from its official GitHub.\n4. Patch your supported app and confirm the GmsCore Support patch is enabled.",
  ),
  MicroGGuideItem(
    id = "guide_companions",
    title = "DroidGuard & UnifiedNlp",
    subtitle = "Play Integrity & offline location helpers",
    details = "• DroidGuard (org.microg.gms.droidguard): optional helper on full microG ROMs for older SafetyNet/integrity compatibility. Modern banking/Play Integrity checks may still fail on unlocked bootloaders or custom ROMs.\n• UnifiedNlp (org.microg.nlp): provides optional network/cell-tower location without Google servers (useful on de-Googled phones).",
  ),
  MicroGGuideItem(
    id = "guide_github_login",
    title = "Can microG-RE fix GitHub APK login?",
    subtitle = "Short answer: No — here's why",
    details = "Firebase Google Sign-In in GitHub-built APKs fails because:\n1. GitHub sync omits app/google-services.json (required to validate tokens).\n2. GitHub generates a different APK signing SHA-1 key than AI Studio.\n3. microG-RE only serves apps patched for app.revanced.android.gms, not standard Credential Manager apps.\n\nBecause this app now runs 100% locally with zero login and zero cloud backups, it works cleanly on GitHub APKs, stock phones, and de-Googled microG phones alike.",
  ),
)

private val MicroGChecklist = listOf(
  Triple("mg_install", "1. Install microG-RE (app.revanced.android.gms)", "Use only official GitHub releases of ReVanced GmsCore / microG-RE."),
  Triple("mg_battery", "2. Disable battery optimization for microG-RE", "Set microG-RE to Unrestricted battery so push messaging and sign-in stay awake."),
  Triple("mg_signin", "3. Sign in inside microG-RE Settings", "Open microG-RE → Google Account to link supported patched apps safely."),
  Triple("mg_cloud", "4. Enable Cloud Messaging (FCM)", "Confirm Device Registration & Cloud Messaging show Connected in microG-RE."),
  Triple("mg_revanced", "5. Pair with ReVanced Manager", "Include the GmsCore Support patch when patching supported apps."),
  Triple("mg_spoof", "6. Signature spoofing (full microG ROMs only)", "microG-RE uses its own package ID and does NOT need ROM signature spoofing."),
  Triple("mg_fix_login", "Troubleshooting: Infinite loading / login error", "Clear microG-RE cache, disable battery saver temporarily, and ensure your phone date/time is set to Automatic."),
)

private fun formatApkSize(bytes: Long): String {
  if (bytes <= 0L) return "N/A"
  val mb = bytes / (1024.0 * 1024.0)
  return if (mb >= 1.0) String.format(Locale.US, "%.1f MB", mb)
  else String.format(Locale.US, "%.0f KB", bytes / 1024.0)
}

@Composable
fun AppsScreen(
  apps: List<ManagedAppInfo>,
  microGOverview: MicroGOverview?,
  completedStepIds: Set<String>,
  isLoading: Boolean,
  onRefresh: () -> Unit,
  onLaunchApp: (String) -> Unit,
  onOpenAppInfo: (String) -> Unit,
  onOpenPlayStore: (String) -> Unit,
  onUninstallApp: (String) -> Unit,
  onOpenBatterySettings: () -> Unit,
  onOpenExternalUrl: (String) -> Unit,
  onToggleMicroGStep: (String, Boolean) -> Unit,
  onOpenSettings: () -> Unit,
  onOpenVirusScanner: () -> Unit = {},
  onBack: (() -> Unit)? = null,
  resetTick: Int = 0,
  modifier: Modifier = Modifier,
) {
  if (onBack != null) {
    BackHandler(onBack = onBack)
  }

  val palette = LocalIntegrityColors.current
  var selectedSection by remember { mutableStateOf(AppsTabSection.INSTALLED) }
  var searchQuery by remember { mutableStateOf("") }
  var sortMode by remember { mutableStateOf(AppSortMode.NAME) }
  var expandedPkg by remember { mutableStateOf<String?>(null) }
  val appsListState = rememberLazyListState()

  LaunchedEffect(resetTick) {
    if (resetTick > 0) {
      selectedSection = AppsTabSection.INSTALLED
      searchQuery = ""
      sortMode = AppSortMode.NAME
      expandedPkg = null
      appsListState.scrollToItem(0)
    }
  }

  val installedCount = remember(apps) { apps.count { it.sourceCategory == AppSourceCategory.INSTALLED } }
  val playStoreCount = remember(apps) { apps.count { it.sourceCategory == AppSourceCategory.PLAY_STORE } }
  val builtInCount = remember(apps) { apps.count { it.sourceCategory == AppSourceCategory.BUILT_IN } }

  val displayedApps = remember(apps, selectedSection, searchQuery, sortMode) {
    val bySection = when (selectedSection) {
      AppsTabSection.INSTALLED -> apps.filter { it.sourceCategory == AppSourceCategory.INSTALLED }
      AppsTabSection.PLAY_STORE -> apps.filter { it.sourceCategory == AppSourceCategory.PLAY_STORE }
      AppsTabSection.BUILT_IN -> apps.filter { it.sourceCategory == AppSourceCategory.BUILT_IN }
      AppsTabSection.MICROG -> emptyList()
    }
    val filtered = if (searchQuery.isBlank()) bySection else bySection.filter {
      it.label.contains(searchQuery, ignoreCase = true) ||
        it.packageName.contains(searchQuery, ignoreCase = true)
    }
    when (sortMode) {
      AppSortMode.NAME -> filtered.sortedBy { it.label.lowercase() }
      AppSortMode.SIZE -> filtered.sortedByDescending { it.apkSizeBytes }
      AppSortMode.SDK -> filtered.sortedBy { it.targetSdk }
    }
  }

  Box(
    contentAlignment = Alignment.TopCenter,
    modifier = modifier.fillMaxSize(),
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 720.dp),
    ) {
      // Header
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = if (onBack != null) 4.dp else 16.dp, end = 8.dp, top = 16.dp, bottom = 6.dp),
      ) {
        if (onBack != null) {
          GuardIconButton(
            onClick = onBack,
            modifier = Modifier.testTag("apps_back_button"),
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
            text = "PACKAGE INVENTORY",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary,
          )
          Text(
            text = stringResource(R.string.apps_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = stringResource(R.string.apps_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        GuardIconButton(
          onClick = onOpenVirusScanner,
          modifier = Modifier.testTag("apps_open_virus_scanner"),
        ) {
          Icon(
            imageVector = Icons.Filled.BugReport,
            contentDescription = "Open Virus Scanner",
            tint = MaterialTheme.colorScheme.primary,
          )
        }
        GuardIconButton(
          onClick = onRefresh,
          enabled = !isLoading,
          modifier = Modifier.testTag("apps_refresh_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Refresh,
            contentDescription = "Refresh apps",
            tint = MaterialTheme.colorScheme.primary,
          )
        }
        GuardIconButton(
          onClick = onOpenSettings,
          modifier = Modifier.testTag("apps_open_settings"),
        ) {
          Icon(
            imageVector = Icons.Filled.Settings,
            contentDescription = stringResource(R.string.cd_open_settings),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      // Section Selector Chips
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 4.dp),
      ) {
        AppsTabSection.entries.forEach { section ->
          val countLabel = when (section) {
            AppsTabSection.INSTALLED -> " ($installedCount)"
            AppsTabSection.PLAY_STORE -> " ($playStoreCount)"
            AppsTabSection.BUILT_IN -> " ($builtInCount)"
            AppsTabSection.MICROG -> ""
          }
          FilterChip(
            selected = selectedSection == section,
            onClick = { selectedSection = section },
            label = {
              Text(
                text = "${section.label}$countLabel",
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
              )
            },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
              selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
            modifier = Modifier.testTag("apps_tab_${section.name.lowercase()}"),
          )
        }
      }

      if (selectedSection == AppsTabSection.MICROG) {
        MicroGHubContent(
          overview = microGOverview,
          completedStepIds = completedStepIds,
          onLaunchApp = onLaunchApp,
          onOpenAppInfo = onOpenAppInfo,
          onOpenBatterySettings = onOpenBatterySettings,
          onOpenExternalUrl = onOpenExternalUrl,
          onToggleStep = onToggleMicroGStep,
        )
      } else {
        // Search + Sort bar
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
          OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text(stringResource(R.string.apps_search_hint)) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
              if (searchQuery.isNotEmpty()) {
                GuardIconButton(onClick = { searchQuery = "" }) {
                  Icon(Icons.Filled.Clear, contentDescription = "Clear search")
                }
              }
            },
            singleLine = true,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("apps_search_input"),
          )
          Spacer(modifier = Modifier.height(6.dp))
          Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "SORT:",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            AppSortMode.entries.forEach { mode ->
              FilterChip(
                selected = sortMode == mode,
                onClick = { sortMode = mode },
                label = { Text(mode.label, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
              )
            }
          }
        }

        if (displayedApps.isEmpty()) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .fillMaxSize()
              .padding(32.dp),
          ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Icon(
                imageVector = when (selectedSection) {
                  AppsTabSection.PLAY_STORE -> Icons.Filled.Shop
                  AppsTabSection.BUILT_IN -> Icons.Filled.Android
                  else -> Icons.Filled.Apps
                },
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(40.dp),
              )
              Spacer(modifier = Modifier.height(8.dp))
              Text(
                text = if (isLoading) "Loading installed packages…" else "No apps in this category match your search.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        } else {
          LazyColumn(
            state = appsListState,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
          ) {
            items(displayedApps, key = { it.packageName }) { app ->
              AppRowCard(
                app = app,
                expanded = expandedPkg == app.packageName,
                onToggle = { expandedPkg = if (expandedPkg == app.packageName) null else app.packageName },
                onLaunch = { onLaunchApp(app.packageName) },
                onInfo = { onOpenAppInfo(app.packageName) },
                onPlayStore = { onOpenPlayStore(app.packageName) },
                onUninstall = { onUninstallApp(app.packageName) },
              )
            }
            item { Spacer(modifier = Modifier.height(12.dp)) }
          }
        }
      }
    }
  }
}

@Composable
private fun AppRowCard(
  app: ManagedAppInfo,
  expanded: Boolean,
  onToggle: () -> Unit,
  onLaunch: () -> Unit,
  onInfo: () -> Unit,
  onPlayStore: () -> Unit,
  onUninstall: () -> Unit,
) {
  val palette = LocalIntegrityColors.current
  val iconBitmap = remember(app.packageName, app.icon) {
    runCatching { app.icon?.toBitmap(96, 96)?.asImageBitmap() }.getOrNull()
  }

  Surface(
    color = MaterialTheme.colorScheme.surfaceContainer,
    shape = MaterialTheme.shapes.large,
    border = BorderStroke(1.dp, if (expanded) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else palette.cardBorder),
    modifier = Modifier
      .fillMaxWidth()
      .animateContentSize()
      .clip(MaterialTheme.shapes.large)
      .clickable(onClick = onToggle),
  ) {
    Column(modifier = Modifier.padding(12.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        if (iconBitmap != null) {
          Image(
            bitmap = iconBitmap,
            contentDescription = app.label,
            modifier = Modifier
              .size(44.dp)
              .clip(RoundedCornerShape(10.dp)),
          )
        } else {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(44.dp)
              .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(10.dp)),
          ) {
            Icon(Icons.Filled.Android, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = app.label,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = app.packageName,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            val badgeColor = when (app.sourceCategory) {
              AppSourceCategory.PLAY_STORE -> palette.pass
              AppSourceCategory.BUILT_IN -> palette.info
              AppSourceCategory.INSTALLED -> palette.warn
            }
            MiniBadge(
              text = if (app.isUpdatedSystemApp) "UPDATED SYS" else app.sourceCategory.label.uppercase(),
              color = badgeColor,
            )
            if (app.isDebuggable) {
              MiniBadge(text = "DEBUG", color = palette.fail)
            }
            Text(
              text = "v${app.versionName} • ${formatApkSize(app.apkSizeBytes)}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
        Icon(
          imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      AnimatedVisibility(visible = expanded) {
        Column(modifier = Modifier.padding(top = 12.dp)) {
          Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("Target SDK ${app.targetSdk}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
              text = "Installer: ${app.installerPackage ?: "Direct / OEM"}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Spacer(modifier = Modifier.height(10.dp))
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            GuardButton(
              onClick = onLaunch,
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
              modifier = Modifier.weight(1f),
            ) {
              ButtonLabel("Open")
            }
            GuardOutlinedButton(
              onClick = onInfo,
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
              modifier = Modifier.weight(1f),
            ) {
              ButtonLabel("Info")
            }
            if (!app.isSystemApp) {
              GuardOutlinedButton(
                onClick = onUninstall,
                border = BorderStroke(1.dp, palette.fail.copy(alpha = 0.55f)),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f),
              ) {
                ButtonLabel("Remove", color = palette.fail)
              }
            } else {
              GuardOutlinedButton(
                onClick = onPlayStore,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f),
              ) {
                ButtonLabel("Store")
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun MiniBadge(text: String, color: Color) {
  Surface(
    color = color.copy(alpha = 0.14f),
    shape = RoundedCornerShape(6.dp),
    border = BorderStroke(1.dp, color.copy(alpha = 0.35f)),
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      color = color,
      fontWeight = FontWeight.SemiBold,
      maxLines = 1,
      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
    )
  }
}

@Composable
private fun MicroGHubContent(
  overview: MicroGOverview?,
  completedStepIds: Set<String>,
  onLaunchApp: (String) -> Unit,
  onOpenAppInfo: (String) -> Unit,
  onOpenBatterySettings: () -> Unit,
  onOpenExternalUrl: (String) -> Unit,
  onToggleStep: (String, Boolean) -> Unit,
) {
  val palette = LocalIntegrityColors.current
  LazyColumn(
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    modifier = Modifier.fillMaxSize(),
  ) {
    item {
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.extraLarge,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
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
              Icon(Icons.Filled.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(R.string.microg_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
              )
              Text(
                text = stringResource(R.string.microg_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          Spacer(modifier = Modifier.height(12.dp))
          val statusText = when {
            overview == null -> "Inspecting microG-RE components…"
            overview.hasMicroGRe -> "microG-RE is installed and detected."
            overview.hasLegacyMicroG -> "Legacy Vanced microG found — upgrade to microG-RE for better compatibility."
            overview.hasPlayServices -> "Standard Google Play Services / GmsCore detected."
            else -> "No microG-RE or Play Services package detected on this device."
          }
          Text(
            text = statusText,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Spacer(modifier = Modifier.height(12.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            GuardButton(
              onClick = { onOpenExternalUrl("https://github.com/ReVanced/GmsCore/releases") },
              modifier = Modifier.weight(1f).testTag("microg_open_releases"),
            ) {
              Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              ButtonLabel("microG-RE")
            }
            GuardOutlinedButton(
              onClick = onOpenBatterySettings,
              modifier = Modifier.weight(1f).testTag("microg_open_battery"),
            ) {
              Icon(Icons.Filled.BatteryAlert, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              ButtonLabel("Battery Opt.")
            }
          }
          Spacer(modifier = Modifier.height(8.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            GuardOutlinedButton(
              onClick = { onOpenExternalUrl("https://github.com/ReVanced/revanced-manager/releases") },
              modifier = Modifier.weight(1f).testTag("microg_open_revanced_mgr"),
            ) {
              Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              ButtonLabel("ReVanced Mgr")
            }
            GuardOutlinedButton(
              onClick = { onOpenExternalUrl("https://github.com/microg/GmsCore/wiki") },
              modifier = Modifier.weight(1f).testTag("microg_open_wiki"),
            ) {
              Icon(Icons.Filled.Info, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              ButtonLabel("microG Wiki")
            }
          }
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = "External links are blocked automatically while Offline Mode is turned ON.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    item {
      SectionHeader(eyebrow = "Guides & Explanations", title = "What Each Tool Does")
    }
    items(MicroGGuides, key = { it.id }) { guide ->
      var expanded by remember { mutableStateOf(guide.id == "guide_microg_re") }
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, if (expanded) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else palette.cardBorder),
        modifier = Modifier
          .fillMaxWidth()
          .animateContentSize()
          .clip(MaterialTheme.shapes.large)
          .clickable { expanded = !expanded }
          .testTag(guide.id),
      ) {
        Column(modifier = Modifier.padding(14.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
              Text(guide.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground)
              Text(guide.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
            Icon(
              imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
              contentDescription = if (expanded) "Collapse guide" else "Expand guide",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          AnimatedVisibility(visible = expanded) {
            Column {
              Spacer(modifier = Modifier.height(8.dp))
              Text(
                text = guide.details,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }

    if (overview != null) {
      item {
        SectionHeader(eyebrow = "Detected Packages", title = "Installed Status")
      }
      items(overview.components, key = { it.packageName }) { comp ->
        MicroGComponentCard(
          comp = comp,
          onLaunch = { onLaunchApp(comp.packageName) },
          onInfo = { onOpenAppInfo(comp.packageName) },
        )
      }
    }

    item {
      SectionHeader(eyebrow = "Setup & Reliability", title = "microG-RE Checklist")
    }
    items(MicroGChecklist, key = { it.first }) { (id, title, desc) ->
      val checked = id in completedStepIds
      Surface(
        color = if (checked) palette.passContainer.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, if (checked) palette.pass.copy(alpha = 0.4f) else palette.cardBorder),
        modifier = Modifier
          .fillMaxWidth()
          .clip(MaterialTheme.shapes.large)
          .clickable { onToggleStep(id, !checked) },
      ) {
        Row(
          verticalAlignment = Alignment.Top,
          modifier = Modifier.padding(start = 6.dp, end = 14.dp, top = 8.dp, bottom = 10.dp),
        ) {
          Checkbox(checked = checked, onCheckedChange = { onToggleStep(id, it) })
          Column(modifier = Modifier.padding(top = 10.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
            Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }
      }
    }

    item { Spacer(modifier = Modifier.height(12.dp)) }
  }
}

@Composable
private fun MicroGComponentCard(
  comp: MicroGComponentStatus,
  onLaunch: () -> Unit,
  onInfo: () -> Unit,
) {
  val palette = LocalIntegrityColors.current
  val accent = if (comp.isInstalled) palette.pass else MaterialTheme.colorScheme.onSurfaceVariant
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainer,
    shape = MaterialTheme.shapes.large,
    border = BorderStroke(1.dp, if (comp.isInstalled) palette.pass.copy(alpha = 0.35f) else palette.cardBorder),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = if (comp.isInstalled) Icons.Filled.CheckCircle else Icons.Filled.Info,
          contentDescription = null,
          tint = accent,
          modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(comp.displayName, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
          Text(comp.packageName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          Text(
            text = if (comp.isInstalled) "Installed • v${comp.versionName ?: "?"}" else comp.role,
            style = MaterialTheme.typography.bodySmall,
            color = if (comp.isInstalled) palette.pass else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      if (comp.isInstalled) {
        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          if (comp.isLaunchable) {
            GuardButton(onClick = onLaunch, modifier = Modifier.weight(1f)) {
              ButtonLabel("Open")
            }
          }
          GuardOutlinedButton(onClick = onInfo, modifier = Modifier.weight(1f)) {
            ButtonLabel("App Info")
          }
        }
      }
    }
  }
}
