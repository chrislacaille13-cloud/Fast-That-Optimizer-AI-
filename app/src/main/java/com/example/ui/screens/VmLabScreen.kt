package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.vm.SandboxDryRunResult
import com.example.core.vm.VmCatalogItem
import com.example.core.vm.VmCommandExecutor
import com.example.core.vm.VmCompatRating
import com.example.core.vm.VmHardwareProbe
import com.example.core.vm.VmHelperStatus
import com.example.core.vm.VmLabEngine
import com.example.core.vm.VmPlatformCategory
import com.example.core.vm.VmWorkspaceManager
import com.example.ui.LabTab
import com.example.ui.components.BuiltInVmWorkspaceSection
import com.example.ui.components.ButtonLabel
import com.example.ui.components.GuardButton
import com.example.ui.components.GuardIconButton
import com.example.ui.components.GuardOutlinedButton
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalIntegrityColors
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

private enum class VmLabMainMode(val label: String) {
  BUILT_IN("Built-In VMs"),
  SETUP_KITS("Full OS Setup Kits"),
}

@Composable
fun VmLabScreen(
  vmLabEngine: VmLabEngine,
  vmWorkspaceManager: VmWorkspaceManager,
  vmCommandExecutor: VmCommandExecutor,
  offlineMode: Boolean,
  onLaunchApp: (String) -> Unit,
  onOpenAppInfo: (String) -> Unit,
  onOpenExternalUrl: (String) -> Unit,
  onCopyCommand: (String, String) -> Unit,
  onOpenSecurityLab: (LabTab) -> Unit,
  onOpenSettings: () -> Unit,
  onSendZipToApkLab: ((File) -> Unit)? = null,
  onShareFile: ((File, String, String) -> Unit)? = null,
  onBack: (() -> Unit)? = null,
  resetTick: Int = 0,
) {
  if (onBack != null) {
    BackHandler(onBack = onBack)
  }

  val listState = rememberLazyListState()
  val scope = rememberCoroutineScope()
  val palette = LocalIntegrityColors.current

  var mainMode by remember { mutableStateOf(VmLabMainMode.BUILT_IN) }
  var probe by remember { mutableStateOf<VmHardwareProbe?>(null) }
  var isProbing by remember { mutableStateOf(true) }
  var selectedCategory by remember { mutableStateOf(VmPlatformCategory.ALL) }
  var expandedItemId by remember { mutableStateOf<String?>(null) }

  var isRunningSandbox by remember { mutableStateOf(false) }
  var sandboxResult by remember { mutableStateOf<SandboxDryRunResult?>(null) }
  var sandboxNotes by remember { mutableStateOf("") }
  var sandboxStatusMessage by remember { mutableStateOf<String?>(null) }

  fun refreshProbe() {
    scope.launch {
      isProbing = true
      probe = vmLabEngine.collectHardwareProbe()
      isProbing = false
    }
  }

  LaunchedEffect(Unit) {
    probe = vmLabEngine.collectHardwareProbe()
    sandboxNotes = vmLabEngine.readSandboxNotes()
    isProbing = false
  }

  LaunchedEffect(resetTick) {
    if (resetTick > 0) {
      mainMode = VmLabMainMode.BUILT_IN
      selectedCategory = VmPlatformCategory.ALL
      expandedItemId = null
      listState.scrollToItem(0)
    }
  }

  val filteredCatalog = remember(selectedCategory) {
    when (selectedCategory) {
      VmPlatformCategory.ALL -> VmLabEngine.catalog
      VmPlatformCategory.SANDBOX -> emptyList()
      else -> VmLabEngine.catalog.filter { it.category == selectedCategory }
    }
  }

  Box(
    modifier = Modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      state = listState,
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 760.dp)
        .testTag("vm_lab_list"),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Top Header
      item(key = "vm_header") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (onBack != null) {
            GuardIconButton(
              onClick = onBack,
              modifier = Modifier.testTag("vm_back_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = MaterialTheme.colorScheme.onSurface,
              )
            }
            Spacer(Modifier.width(4.dp))
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "VM & Sandbox Lab",
              style = MaterialTheme.typography.headlineSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onBackground,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "Real hardware probe • Android, Linux & more",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          GuardIconButton(
            onClick = { refreshProbe() },
            enabled = !isProbing,
            modifier = Modifier.testTag("vm_refresh_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Refresh,
              contentDescription = "Refresh hardware probe",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          GuardIconButton(
            onClick = onOpenSettings,
            modifier = Modifier.testTag("vm_settings_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Settings,
              contentDescription = "Settings",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // Offline Mode notice if active
      if (offlineMode) {
        item(key = "vm_offline_banner") {
          Surface(
            color = palette.warnContainer,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, palette.warn.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.WifiOff,
                contentDescription = "Offline Mode active",
                tint = palette.warn,
                modifier = Modifier.size(20.dp),
              )
              Text(
                text = "Offline Mode is on: hardware probe, setup commands, and in-app sandbox work fully offline, while external download links are blocked.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }
      }

      // Top Mode Switcher: Built-In VMs vs Full OS Setup Kits
      item(key = "vm_main_mode_switch") {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          VmLabMainMode.entries.forEach { mode ->
            val selected = mainMode == mode
            FilterChip(
              selected = selected,
              onClick = { mainMode = mode },
              label = {
                Text(
                  text = mode.label,
                  fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                  maxLines = 1,
                  softWrap = false,
                )
              },
              leadingIcon = {
                Icon(
                  imageVector = if (mode == VmLabMainMode.BUILT_IN) Icons.Filled.Terminal else Icons.Filled.Memory,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
              },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
              ),
              modifier = Modifier.testTag("vm_mode_${mode.name.lowercase(Locale.US)}"),
            )
          }
        }
      }

      if (mainMode == VmLabMainMode.BUILT_IN) {
        item(key = "vm_built_in_workspace") {
          BuiltInVmWorkspaceSection(
            workspaceManager = vmWorkspaceManager,
            commandExecutor = vmCommandExecutor,
            offlineMode = offlineMode,
            onCopyText = onCopyCommand,
            resetTick = resetTick,
            onOpenSetupKits = { mainMode = VmLabMainMode.SETUP_KITS },
            onSendZipToApkLab = onSendZipToApkLab,
            onShareFile = onShareFile,
          )
        }
      } else {
        // Hardware Virtualization Capability Card
        item(key = "vm_probe_card") {
          HardwareProbeCard(
            probe = probe,
            isProbing = isProbing,
            onRefresh = { refreshProbe() },
          )
        }

      // Honest Platform Explanation Card
      item(key = "vm_honesty_card") {
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainerLow,
          shape = RoundedCornerShape(16.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
          ) {
            Icon(
              imageVector = Icons.Filled.Info,
              contentDescription = "Important platform note",
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier
                .padding(top = 2.dp)
                .size(20.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                text = "Why there isn't a full OS VM hidden inside this APK",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = "Android blocks normal non-root apps from running a full hypervisor or shipping external OS binaries inside a single APK. Instead of a fake simulation, this lab gives you: (1) a live hardware virtualization check, (2) a safe in-app dry-run sandbox for app testing, and (3) real setup kits for Android, Linux, and Windows/QEMU virtual machines.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      // Horizontal Category Filter Chips
      item(key = "vm_category_filters") {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          VmPlatformCategory.entries.forEach { category ->
            val selected = selectedCategory == category
            FilterChip(
              selected = selected,
              onClick = { selectedCategory = category },
              label = {
                Text(
                  text = category.label,
                  maxLines = 1,
                  softWrap = false,
                )
              },
              leadingIcon = {
                val icon = when (category) {
                  VmPlatformCategory.ALL -> Icons.Filled.Memory
                  VmPlatformCategory.ANDROID -> Icons.Filled.Android
                  VmPlatformCategory.LINUX -> Icons.Filled.Terminal
                  VmPlatformCategory.MORE -> Icons.Filled.DeveloperBoard
                  VmPlatformCategory.SANDBOX -> Icons.Filled.Science
                }
                Icon(
                  imageVector = icon,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
              },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
              ),
              modifier = Modifier.testTag("vm_filter_${category.name.lowercase(Locale.US)}"),
            )
          }
        }
      }

      // Safe In-App Sandbox Section (shown on ALL or SANDBOX)
      if (selectedCategory == VmPlatformCategory.ALL || selectedCategory == VmPlatformCategory.SANDBOX) {
        item(key = "vm_sandbox_header") {
          SectionHeader(
            eyebrow = "Isolated Test Area",
            title = "Built-In Safe App Sandbox",
          )
        }
        item(key = "vm_sandbox_card") {
          SafeSandboxCard(
            isRunning = isRunningSandbox,
            result = sandboxResult,
            notes = sandboxNotes,
            statusMessage = sandboxStatusMessage,
            onNotesChange = { sandboxNotes = it },
            onRunDryRun = {
              scope.launch {
                isRunningSandbox = true
                sandboxStatusMessage = null
                sandboxResult = vmLabEngine.runDryRunSandboxTest()
                sandboxStatusMessage = if (sandboxResult?.sha256CheckPassed == true) {
                  "Dry-run completed. No real app files or settings were modified."
                } else {
                  "Dry-run finished, but sandbox hash verification did not match."
                }
                isRunningSandbox = false
              }
            },
            onSaveNotes = {
              scope.launch {
                vmLabEngine.saveSandboxNotes(sandboxNotes)
                sandboxStatusMessage = "Sandbox notes saved inside isolated vm_sandbox/ folder."
              }
            },
            onResetSandbox = {
              scope.launch {
                val freed = vmLabEngine.resetSandboxWorkspace()
                sandboxNotes = ""
                sandboxResult = null
                sandboxStatusMessage = "Sandbox reset (${formatBytes(freed)} cleared). Real app data untouched."
              }
            },
            onOpenSecurityLab = { onOpenSecurityLab(LabTab.VIRUS_SCANNER) },
          )
        }
      }

      // Real VM & Container Catalog
      if (filteredCatalog.isNotEmpty()) {
        item(key = "vm_catalog_header") {
          SectionHeader(
            eyebrow = "Hardware-Checked Setup Kits",
            title = when (selectedCategory) {
              VmPlatformCategory.ALL -> "Real VM & Container Setup Kits (${filteredCatalog.size})"
              VmPlatformCategory.ANDROID -> "Android Sandboxes & VMs (${filteredCatalog.size})"
              VmPlatformCategory.LINUX -> "Linux Virtual Machines & Shells (${filteredCatalog.size})"
              VmPlatformCategory.MORE -> "Windows & Custom OS Emulators (${filteredCatalog.size})"
              VmPlatformCategory.SANDBOX -> ""
            },
          )
        }
        items(filteredCatalog, key = { it.id }) { item ->
          val currentProbe = probe
          val rating = if (currentProbe != null) {
            vmLabEngine.evaluateCompatibility(item, currentProbe)
          } else {
            VmCompatRating.SUPPORTED
          }
          val helperStatus = item.packageName?.let { currentProbe?.helpers?.get(it) }
          VmCatalogCard(
            item = item,
            rating = rating,
            helperStatus = helperStatus,
            isExpanded = expandedItemId == item.id,
            offlineMode = offlineMode,
            onToggleExpand = {
              expandedItemId = if (expandedItemId == item.id) null else item.id
            },
            onLaunchApp = onLaunchApp,
            onOpenAppInfo = onOpenAppInfo,
            onCopyCommand = onCopyCommand,
            onOpenExternalUrl = onOpenExternalUrl,
          )
        }
      }
      } // end SETUP_KITS mode
    }
  }
}

@Composable
private fun HardwareProbeCard(
  probe: VmHardwareProbe?,
  isProbing: Boolean,
  onRefresh: () -> Unit,
) {
  val palette = LocalIntegrityColors.current
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainer,
    shape = RoundedCornerShape(18.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("vm_hardware_probe_card"),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Box(
          modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primaryContainer),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Filled.Memory,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Device Virtualization Probe",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = if (probe != null) {
              "Android ${probe.androidRelease} (API ${probe.androidSdk}) • ${probe.primaryAbi}"
            } else {
              "Inspecting CPU, RAM, storage & VM features…"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (isProbing) {
          CircularProgressIndicator(
            modifier = Modifier.size(20.dp),
            strokeWidth = 2.dp,
          )
        }
      }

      if (probe != null) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          ProbeStatTile(
            label = "CPU",
            value = "${probe.cpuCores} cores",
            sub = if (probe.isArm64) "ARM64 ready" else probe.primaryAbi,
            modifier = Modifier.weight(1f),
          )
          ProbeStatTile(
            label = "RAM",
            value = String.format(Locale.US, "%.1f GB", probe.totalRamMb / 1024.0),
            sub = String.format(Locale.US, "%.1f GB free", probe.freeRamMb / 1024.0),
            modifier = Modifier.weight(1f),
          )
          ProbeStatTile(
            label = "Storage",
            value = String.format(Locale.US, "%.1f GB", probe.freeStorageGb),
            sub = "free space",
            modifier = Modifier.weight(1f),
          )
        }

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          CapabilityChip(
            label = "AVF",
            enabled = probe.hasAvfFeature,
            positiveColor = palette.pass,
            positiveBg = palette.passContainer,
          )
          CapabilityChip(
            label = "KVM",
            enabled = probe.hasKvmDevice,
            positiveColor = palette.pass,
            positiveBg = palette.passContainer,
          )
          CapabilityChip(
            label = "vsock",
            enabled = probe.hasVsockDevice,
            positiveColor = palette.pass,
            positiveBg = palette.passContainer,
          )
          CapabilityChip(
            label = "Work Profile",
            enabled = probe.hasWorkProfileSupport,
            positiveColor = palette.pass,
            positiveBg = palette.passContainer,
          )
        }

        val installedCount = probe.helpers.values.count { it.isInstalled }
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = "$installedCount of ${probe.helpers.size} VM helper apps detected on this phone",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          GuardOutlinedButton(
            onClick = onRefresh,
            enabled = !isProbing,
            modifier = Modifier.testTag("vm_probe_recheck_button"),
          ) {
            ButtonLabel("Re-check")
          }
        }
      }
    }
  }
}

@Composable
private fun ProbeStatTile(
  label: String,
  value: String,
  sub: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    shape = RoundedCornerShape(12.dp),
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = value,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = sub,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun CapabilityChip(
  label: String,
  enabled: Boolean,
  positiveColor: Color,
  positiveBg: Color,
) {
  Surface(
    color = if (enabled) positiveBg else MaterialTheme.colorScheme.surfaceContainerHigh,
    shape = RoundedCornerShape(999.dp),
    border = BorderStroke(
      width = 1.dp,
      color = if (enabled) positiveColor.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant,
    ),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Icon(
        imageVector = if (enabled) Icons.Filled.CheckCircle else Icons.Filled.WarningAmber,
        contentDescription = "$label ${if (enabled) "available" else "not exposed"}",
        tint = if (enabled) positiveColor else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(14.dp),
      )
      Text(
        text = "$label: ${if (enabled) "Yes" else "No"}",
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Medium,
        color = if (enabled) positiveColor else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        softWrap = false,
      )
    }
  }
}

@Composable
private fun SafeSandboxCard(
  isRunning: Boolean,
  result: SandboxDryRunResult?,
  notes: String,
  statusMessage: String?,
  onNotesChange: (String) -> Unit,
  onRunDryRun: () -> Unit,
  onSaveNotes: () -> Unit,
  onResetSandbox: () -> Unit,
  onOpenSecurityLab: () -> Unit,
) {
  val palette = LocalIntegrityColors.current
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainer,
    shape = RoundedCornerShape(18.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("vm_sandbox_card"),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Box(
          modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.secondaryContainer),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Filled.Science,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Safe In-App Sandbox",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "Dry-Run • Not a Full OS VM",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Medium,
          )
        }
      }

      Text(
        text = "Test cache cleanup estimates, isolated file read/write & SHA-256 verification, and scratch notes inside a dedicated vm_sandbox/ folder — without modifying your real phone settings, database, or cached files.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        GuardButton(
          onClick = onRunDryRun,
          enabled = !isRunning,
          modifier = Modifier
            .weight(1f)
            .testTag("vm_sandbox_dry_run_button"),
        ) {
          if (isRunning) {
            CircularProgressIndicator(
              modifier = Modifier.size(16.dp),
              strokeWidth = 2.dp,
              color = MaterialTheme.colorScheme.onPrimary,
            )
            Spacer(Modifier.width(8.dp))
          } else {
            Icon(
              imageVector = Icons.Filled.PlayArrow,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
          }
          ButtonLabel(if (isRunning) "Testing…" else "Run Dry-Run Test")
        }
        GuardOutlinedButton(
          onClick = onResetSandbox,
          enabled = !isRunning,
          modifier = Modifier.testTag("vm_sandbox_reset_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.DeleteSweep,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(6.dp))
          ButtonLabel("Reset")
        }
      }

      if (result != null) {
        val timeText = remember(result.timestampMillis) {
          DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(result.timestampMillis))
        }
        Surface(
          color = if (result.sha256CheckPassed) palette.passContainer else palette.failContainer,
          shape = RoundedCornerShape(14.dp),
          border = BorderStroke(
            width = 1.dp,
            color = (if (result.sha256CheckPassed) palette.pass else palette.fail).copy(alpha = 0.4f),
          ),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = if (result.sha256CheckPassed) Icons.Filled.VerifiedUser else Icons.Filled.WarningAmber,
                contentDescription = null,
                tint = if (result.sha256CheckPassed) palette.pass else palette.fail,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = if (result.sha256CheckPassed) {
                  "SHA-256 Sandbox Check Passed ($timeText)"
                } else {
                  "SHA-256 Sandbox Check Failed ($timeText)"
                },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (result.sha256CheckPassed) palette.pass else palette.fail,
              )
            }
            Text(
              text = "• Cache preview (untouched): ${result.cacheFileCount} files (${formatBytes(result.cacheBytes)})",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "• Stale temp preview: ${result.staleTempCount} files (${formatBytes(result.staleTempBytes)})",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "• Sandbox folder size: ${formatBytes(result.sandboxDirBytes)}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "• Readback hash: ${result.testHashPrefix}…",
              style = MaterialTheme.typography.labelSmall,
              fontFamily = FontFamily.Monospace,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      OutlinedTextField(
        value = notes,
        onValueChange = onNotesChange,
        label = { Text("Isolated Sandbox Notes (vm_sandbox/sandbox_notes.txt)") },
        placeholder = { Text("Jot test commands, flags, or APK results here…") },
        minLines = 2,
        maxLines = 4,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("vm_sandbox_notes_input"),
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        GuardOutlinedButton(
          onClick = onSaveNotes,
          modifier = Modifier.testTag("vm_sandbox_save_note"),
        ) {
          Icon(
            imageVector = Icons.Filled.Save,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(6.dp))
          ButtonLabel("Save Note")
        }
        GuardOutlinedButton(
          onClick = onOpenSecurityLab,
          modifier = Modifier
            .weight(1f)
            .testTag("vm_open_security_lab"),
        ) {
          Icon(
            imageVector = Icons.Filled.BugReport,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(6.dp))
          ButtonLabel("Scan APK / ZIP First")
        }
      }

      if (!statusMessage.isNullOrBlank()) {
        Text(
          text = statusMessage,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary,
        )
      }
    }
  }
}

@Composable
private fun VmCatalogCard(
  item: VmCatalogItem,
  rating: VmCompatRating,
  helperStatus: VmHelperStatus?,
  isExpanded: Boolean,
  offlineMode: Boolean,
  onToggleExpand: () -> Unit,
  onLaunchApp: (String) -> Unit,
  onOpenAppInfo: (String) -> Unit,
  onCopyCommand: (String, String) -> Unit,
  onOpenExternalUrl: (String) -> Unit,
) {
  val palette = LocalIntegrityColors.current
  val (ratingColor, ratingBg) = when (rating) {
    VmCompatRating.READY -> palette.pass to palette.passContainer
    VmCompatRating.SUPPORTED -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.primaryContainer
    VmCompatRating.LIMITED -> palette.warn to palette.warnContainer
    VmCompatRating.UNSUPPORTED -> palette.fail to palette.failContainer
  }
  val categoryIcon: ImageVector = when (item.category) {
    VmPlatformCategory.ANDROID -> Icons.Filled.Android
    VmPlatformCategory.LINUX -> Icons.Filled.Terminal
    VmPlatformCategory.MORE -> Icons.Filled.DeveloperBoard
    else -> Icons.Filled.Memory
  }

  Surface(
    color = MaterialTheme.colorScheme.surfaceContainer,
    shape = RoundedCornerShape(16.dp),
    border = BorderStroke(
      width = 1.dp,
      color = if (isExpanded) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant,
    ),
    modifier = Modifier
      .fillMaxWidth()
      .animateContentSize()
      .testTag("vm_item_${item.id}"),
  ) {
    Column {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clickable(onClick = onToggleExpand)
          .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Box(
          modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(ratingBg),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = categoryIcon,
            contentDescription = null,
            tint = ratingColor,
            modifier = Modifier.size(22.dp),
          )
        }
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
          Text(
            text = item.title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = item.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            SmallMetaPill(
              text = rating.label,
              contentColor = ratingColor,
              containerColor = ratingBg,
            )
            if (!item.rootNeeded) {
              SmallMetaPill(
                text = "No Root",
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
              )
            }
            SmallMetaPill(
              text = "${item.minRamGb} GB RAM • ${String.format(Locale.US, "%.1f", item.minStorageGb)} GB",
              contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
              containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            )
            if (item.packageName != null) {
              val installed = helperStatus?.isInstalled == true
              SmallMetaPill(
                text = if (installed) {
                  val ver = helperStatus?.versionName?.takeIf { it.isNotBlank() }
                  if (ver != null) "Installed v$ver" else "Installed"
                } else {
                  "Not Installed"
                },
                contentColor = if (installed) palette.pass else MaterialTheme.colorScheme.onSurfaceVariant,
                containerColor = if (installed) palette.passContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
              )
            }
          }
        }
        Icon(
          imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
          contentDescription = if (isExpanded) "Collapse details" else "Expand details",
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      AnimatedVisibility(visible = isExpanded) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = item.description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
          )

          Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = "Setup Steps",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
              )
              item.setupSteps.forEachIndexed { idx, step ->
                Text(
                  text = "${idx + 1}. $step",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }

          if (!item.copyCommand.isNullOrBlank()) {
            Surface(
              color = MaterialTheme.colorScheme.surfaceContainerHighest,
              shape = RoundedCornerShape(12.dp),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  text = item.copyCommand,
                  style = MaterialTheme.typography.bodySmall,
                  fontFamily = FontFamily.Monospace,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                GuardOutlinedButton(
                  onClick = {
                    onCopyCommand(item.copyCommandLabel ?: "VM Command", item.copyCommand)
                  },
                  modifier = Modifier.testTag("vm_copy_${item.id}"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(Modifier.width(6.dp))
                  ButtonLabel(item.copyCommandLabel ?: "Copy Command")
                }
              }
            }
          }

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            val pkg = item.packageName
            if (pkg != null && helperStatus?.isInstalled == true) {
              if (helperStatus.isLaunchable) {
                GuardButton(
                  onClick = { onLaunchApp(pkg) },
                  modifier = Modifier.testTag("vm_open_${item.id}"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(Modifier.width(4.dp))
                  ButtonLabel("Open")
                }
              }
              GuardOutlinedButton(
                onClick = { onOpenAppInfo(pkg) },
                modifier = Modifier.testTag("vm_info_${item.id}"),
              ) {
                ButtonLabel("App Info")
              }
            }
            if (!item.officialUrl.isNullOrBlank()) {
              GuardOutlinedButton(
                onClick = { onOpenExternalUrl(item.officialUrl) },
                modifier = Modifier.testTag("vm_link_${item.id}"),
              ) {
                Icon(
                  imageVector = if (offlineMode) Icons.Filled.WifiOff else Icons.AutoMirrored.Filled.OpenInNew,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                ButtonLabel(if (offlineMode) "Blocked (Offline)" else item.officialLinkLabel)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SmallMetaPill(
  text: String,
  contentColor: Color,
  containerColor: Color,
) {
  Surface(
    color = containerColor,
    shape = RoundedCornerShape(999.dp),
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      color = contentColor,
      fontWeight = FontWeight.Medium,
      maxLines = 1,
      softWrap = false,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
    )
  }
}

private fun formatBytes(bytes: Long): String {
  if (bytes < 1024L) return "$bytes B"
  val kb = bytes / 1024.0
  if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
  val mb = kb / 1024.0
  if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
  return String.format(Locale.US, "%.2f GB", mb / 1024.0)
}
