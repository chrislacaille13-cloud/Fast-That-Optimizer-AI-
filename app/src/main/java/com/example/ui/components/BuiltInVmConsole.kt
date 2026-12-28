package com.example.ui.components

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.FileCopy
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.builder.ApkDownloadHelper
import com.example.core.vm.TerminalLineKind
import com.example.core.vm.VmCommandExecutor
import com.example.core.vm.VmFileInspection
import com.example.core.vm.VmFsEntry
import com.example.core.vm.VmInstance
import com.example.core.vm.VmOneTapApkBuilder
import com.example.core.vm.VmOneTapApkResult
import com.example.core.vm.VmProfileType
import com.example.core.vm.VmSandboxZipRef
import com.example.core.vm.VmSessionState
import com.example.core.vm.VmSnapshotInfo
import com.example.core.vm.VmWorkspaceManager
import com.example.ui.theme.LocalIntegrityColors
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

private enum class ActiveVmSubTab(val label: String) {
  GUI("GUI Emulator"),
  CONSOLE("Console"),
  FILES("Files"),
  SNAPSHOTS("Snapshots"),
}

@Composable
fun BuiltInVmWorkspaceSection(
  workspaceManager: VmWorkspaceManager,
  commandExecutor: VmCommandExecutor,
  offlineMode: Boolean,
  onCopyText: (String, String) -> Unit,
  resetTick: Int,
  onOpenSetupKits: () -> Unit = {},
  onSendZipToApkLab: ((File) -> Unit)? = null,
  onShareFile: ((File, String, String) -> Unit)? = null,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val palette = LocalIntegrityColors.current

  val instances = remember { mutableStateListOf<VmInstance>() }
  val sessions = remember { mutableStateMapOf<String, VmSessionState>() }
  var activeVmId by remember { mutableStateOf<String?>(null) }
  var activeSubTab by remember { mutableStateOf(ActiveVmSubTab.GUI) }
  var fsEntries by remember { mutableStateOf<List<VmFsEntry>>(emptyList()) }
  var browserPath by remember { mutableStateOf("/") }
  var snapshots by remember { mutableStateOf<List<VmSnapshotInfo>>(emptyList()) }
  var inspectedFile by remember { mutableStateOf<VmFileInspection?>(null) }
  var showCreateDialog by remember { mutableStateOf(false) }
  var guideTarget by remember { mutableStateOf<Pair<VmProfileType, Boolean>?>(null) }
  var statusBanner by remember { mutableStateOf<String?>(null) }
  var busy by remember { mutableStateOf(false) }

  // One-Tap VM APK Builder state
  var sandboxZips by remember { mutableStateOf<List<VmSandboxZipRef>>(emptyList()) }
  var isOneTapBuilding by remember { mutableStateOf(false) }
  var oneTapResult by remember { mutableStateOf<VmOneTapApkResult?>(null) }
  var oneTapError by remember { mutableStateOf<String?>(null) }

  suspend fun reloadInstances(keepSelectedId: String? = activeVmId) {
    val loaded = workspaceManager.loadInstances()
    instances.clear()
    instances.addAll(loaded)
    sandboxZips = VmOneTapApkBuilder.findSandboxZips(workspaceManager, loaded)
    if (keepSelectedId != null && loaded.any { it.id == keepSelectedId }) {
      activeVmId = keepSelectedId
    } else if (activeVmId != null && loaded.none { it.id == activeVmId }) {
      activeVmId = null
    }
  }

  suspend fun refreshVmDetails(vmId: String) {
    fsEntries = workspaceManager.listDirectory(vmId, browserPath)
    snapshots = workspaceManager.listSnapshots(vmId)
  }

  LaunchedEffect(Unit) {
    reloadInstances(null)
  }

  LaunchedEffect(resetTick) {
    if (resetTick > 0) {
      activeVmId = null
      activeSubTab = ActiveVmSubTab.GUI
      inspectedFile = null
      guideTarget = null
    }
  }

  LaunchedEffect(activeVmId, browserPath) {
    val id = activeVmId ?: return@LaunchedEffect
    refreshVmDetails(id)
  }

  val importFileLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
  ) { uri: Uri? ->
    val vmId = activeVmId ?: return@rememberLauncherForActivityResult
    if (uri != null) {
      scope.launch {
        busy = true
        workspaceManager.importUriIntoVm(vmId, uri)
          .onSuccess { info ->
            inspectedFile = info
            statusBanner = "Imported ${info.fileName} into ${info.virtualPath}"
            refreshVmDetails(vmId)
            reloadInstances(vmId)
          }
          .onFailure { err ->
            statusBanner = "Import failed: ${err.message}"
          }
        busy = false
      }
    }
  }

  val oneTapZipLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
  ) { uri: Uri? ->
    if (uri != null) {
      scope.launch {
        isOneTapBuilding = true
        oneTapError = null
        val targetVm = instances.firstOrNull { it.id == activeVmId }
          ?: instances.firstOrNull { it.profile == VmProfileType.ANDROID }
          ?: instances.firstOrNull()
          ?: workspaceManager.loadInstances().first()
        val booted = workspaceManager.setRunning(targetVm.id, true) ?: targetVm
        VmOneTapApkBuilder.runFromUri(workspaceManager, booted, uri)
          .onSuccess { res ->
            oneTapResult = res
            statusBanner = res.summaryText
            reloadInstances(activeVmId)
            if (activeVmId == booted.id) refreshVmDetails(booted.id)
          }
          .onFailure { err ->
            oneTapError = err.message ?: "Could not process ZIP inside VM."
          }
        isOneTapBuilding = false
      }
    }
  }

  val activeInstance = instances.firstOrNull { it.id == activeVmId }

  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    // Honest capability badge card
    Surface(
      color = MaterialTheme.colorScheme.surfaceContainerLow,
      shape = RoundedCornerShape(14.dp),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier.padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
      ) {
        Icon(
          imageVector = Icons.Filled.Info,
          contentDescription = "Built-in sandbox info",
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier
            .padding(top = 2.dp)
            .size(18.dp),
        )
        Text(
          text = "Built-In Isolated Sandboxes (no external downloads, no root). Boot a machine below to run real file ops, inspect APKs/ZIPs, run safe scripts, take ZIP snapshots, and test dry-run checks inside private storage. (Not a kernel hypervisor — use Full OS Setup Kits for full guest OSes.)",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    if (!statusBanner.isNullOrBlank()) {
      Surface(
        color = palette.passContainer,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, palette.pass.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = statusBanner.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = palette.pass,
            modifier = Modifier.weight(1f),
          )
          GuardIconButton(
            onClick = { statusBanner = null },
            modifier = Modifier.testTag("vm_status_dismiss"),
          ) {
            Icon(
              imageVector = Icons.Filled.Close,
              contentDescription = "Dismiss message",
              tint = palette.pass,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }
    }

    // One-Tap VM APK Builder Card (always accessible before booting a VM)
    if (activeInstance == null) {
      VmOneTapApkCard(
        isBuilding = isOneTapBuilding,
        sandboxZips = sandboxZips,
        result = oneTapResult,
        errorMessage = oneTapError,
        onPickAndBuildZip = {
          oneTapError = null
          oneTapZipLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream", "*/*"))
        },
        onQuickBuildSandboxZip = { zipRef ->
          scope.launch {
            isOneTapBuilding = true
            oneTapError = null
            val targetVm = instances.firstOrNull { it.id == zipRef.vmId }
              ?: workspaceManager.loadInstances().firstOrNull { it.id == zipRef.vmId }
              ?: instances.first()
            val booted = workspaceManager.setRunning(targetVm.id, true) ?: targetVm
            VmOneTapApkBuilder.runFromZipFile(workspaceManager, booted, zipRef.file)
              .onSuccess { res ->
                oneTapResult = res
                statusBanner = res.summaryText
                reloadInstances(activeVmId)
              }
              .onFailure { err ->
                oneTapError = err.message ?: "Could not process ${zipRef.fileName}."
              }
            isOneTapBuilding = false
          }
        },
        onSendZipToApkLab = onSendZipToApkLab,
        onCopyScript = onCopyText,
        onInspectApk = { res, apk ->
          scope.launch {
            workspaceManager.inspectVirtualFile(res.vmId, "/", apk.virtualPath)
              .onSuccess { inspectedFile = it }
              .onFailure { oneTapError = it.message }
          }
        },
        onDownloadApk = { apk ->
          scope.launch {
            ApkDownloadHelper.saveToDownloads(context, apk.file, apk.name)
              .onSuccess { res ->
                statusBanner = "Downloaded to ${res.displayPath}"
                Toast.makeText(context, "Saved to ${res.displayPath}", Toast.LENGTH_LONG).show()
              }
              .onFailure { err ->
                val msg = if (err.message == "USE_SAF_PICKER") {
                  "Use Share to save on older Android versions."
                } else {
                  "Download failed: ${err.message}"
                }
                oneTapError = msg
              }
          }
        },
        onShareApk = { apk ->
          if (onShareFile != null) {
            scope.launch {
              runCatching {
                val cached = VmOneTapApkBuilder.copyForSharing(context, apk.file)
                onShareFile(cached, "application/vnd.android.package-archive", apk.name)
              }.onFailure { oneTapError = "Could not share APK: ${it.message}" }
            }
          }
        },
        onOpenVmFiles = { vmId ->
          scope.launch {
            workspaceManager.setRunning(vmId, true)
            activeVmId = vmId
            browserPath = "/apps"
            activeSubTab = ActiveVmSubTab.FILES
            reloadInstances(vmId)
            refreshVmDetails(vmId)
          }
        },
        onDismissResult = {
          oneTapResult = null
          oneTapError = null
        },
      )
    }

    // Active VM Console view OR Machine List
    if (activeInstance != null) {
      val session = sessions[activeInstance.id] ?: commandExecutor.createInitialSession(activeInstance).also {
        sessions[activeInstance.id] = it
      }

      ActiveVmPanel(
        instance = activeInstance,
        session = session,
        activeSubTab = activeSubTab,
        offlineMode = offlineMode,
        browserPath = browserPath,
        fsEntries = fsEntries,
        snapshots = snapshots,
        busy = busy,
        promptText = commandExecutor.formatPrompt(activeInstance, session.cwd),
        onSelectSubTab = { activeSubTab = it },
        onOpenGuide = { guideTarget = activeInstance.profile to true },
        onOpenSetupKits = onOpenSetupKits,
        onCloseConsole = {
          activeVmId = null
        },
        onStopVm = {
          scope.launch {
            workspaceManager.setRunning(activeInstance.id, false)
            reloadInstances(null)
            statusBanner = "Stopped ${activeInstance.name}"
          }
        },
        onToggleNetworkIsolation = {
          scope.launch {
            workspaceManager.toggleNetworkIsolation(activeInstance.id, !activeInstance.networkIsolated)
            reloadInstances(activeInstance.id)
          }
        },
        onRunCommand = { cmdText ->
          scope.launch {
            val outcome = commandExecutor.execute(activeInstance, session, cmdText, offlineMode)
            sessions[activeInstance.id] = outcome.updatedSession
            if (outcome.snapshotRequested) {
              workspaceManager.createSnapshot(activeInstance.id)
                .onSuccess { snap ->
                  statusBanner = "Saved snapshot ${snap.label} (${formatVmBytes(snap.sizeBytes)})"
                  refreshVmDetails(activeInstance.id)
                  reloadInstances(activeInstance.id)
                }
            }
            if (outcome.resetRequested) {
              workspaceManager.resetFilesystem(activeInstance.id)
              browserPath = "/"
              statusBanner = "Filesystem reset to clean starter state."
              refreshVmDetails(activeInstance.id)
              reloadInstances(activeInstance.id)
            } else if (outcome.filesystemChanged) {
              refreshVmDetails(activeInstance.id)
              reloadInstances(activeInstance.id)
            }
          }
        },
        onCopyTranscript = {
          val text = session.lines.joinToString("\n") { it.text }
          onCopyText("${activeInstance.name} Console", text)
        },
        onImportFile = {
          importFileLauncher.launch(arrayOf("*/*"))
        },
        onInspectModel = { info ->
          inspectedFile = info
        },
        onResetFilesystem = {
          scope.launch {
            workspaceManager.resetFilesystem(activeInstance.id)
            browserPath = "/"
            statusBanner = "Filesystem reset to clean starter state."
            refreshVmDetails(activeInstance.id)
            reloadInstances(activeInstance.id)
          }
        },
        onFilesystemMutated = {
          scope.launch {
            refreshVmDetails(activeInstance.id)
            reloadInstances(activeInstance.id)
          }
        },
        workspaceManager = workspaceManager,
        commandExecutor = commandExecutor,
        onNavigateFolder = { path ->
          browserPath = path
        },
        onInspectFile = { path ->
          scope.launch {
            workspaceManager.inspectVirtualFile(activeInstance.id, "/", path)
              .onSuccess { inspectedFile = it }
              .onFailure { statusBanner = it.message }
          }
        },
        onDeleteFile = { entry ->
          scope.launch {
            val f = workspaceManager.resolveSafeFile(activeInstance.id, "/", entry.virtualPath)
            if (f != null && f.exists()) {
              f.deleteRecursively()
              refreshVmDetails(activeInstance.id)
              reloadInstances(activeInstance.id)
              statusBanner = "Deleted ${entry.name}"
            }
          }
        },
        onCreateSnapshot = {
          scope.launch {
            busy = true
            workspaceManager.createSnapshot(activeInstance.id)
              .onSuccess { snap ->
                statusBanner = "Snapshot saved: ${snap.label}"
                refreshVmDetails(activeInstance.id)
                reloadInstances(activeInstance.id)
              }
              .onFailure { statusBanner = "Snapshot failed: ${it.message}" }
            busy = false
          }
        },
        onRestoreSnapshot = { snap ->
          scope.launch {
            busy = true
            workspaceManager.restoreSnapshot(activeInstance.id, snap.id)
              .onSuccess { count ->
                statusBanner = "Restored ${snap.label} ($count files)"
                browserPath = "/"
                refreshVmDetails(activeInstance.id)
                reloadInstances(activeInstance.id)
              }
              .onFailure { statusBanner = "Restore failed: ${it.message}" }
            busy = false
          }
        },
        onDeleteSnapshot = { snap ->
          scope.launch {
            workspaceManager.deleteSnapshot(activeInstance.id, snap.id)
            refreshVmDetails(activeInstance.id)
            reloadInstances(activeInstance.id)
          }
        },
      )
    } else {
      // Machine Inventory Header + Create button
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "Your Sandboxes (${instances.size})",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onBackground,
        )
        GuardButton(
          onClick = { showCreateDialog = true },
          modifier = Modifier.testTag("vm_create_new_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Add,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(4.dp))
          ButtonLabel("New VM")
        }
      }

      instances.forEach { inst ->
        VmInstanceCard(
          instance = inst,
          onBoot = {
            scope.launch {
              val booted = workspaceManager.setRunning(inst.id, true) ?: inst
              if (sessions[inst.id] == null) {
                sessions[inst.id] = commandExecutor.createInitialSession(booted)
              }
              browserPath = "/"
              activeSubTab = ActiveVmSubTab.GUI
              reloadInstances(booted.id)
            }
          },
          onStop = {
            scope.launch {
              workspaceManager.setRunning(inst.id, false)
              reloadInstances(null)
            }
          },
          onSnapshot = {
            scope.launch {
              workspaceManager.createSnapshot(inst.id)
                .onSuccess { snap ->
                  statusBanner = "Snapshot saved for ${inst.name} (${formatVmBytes(snap.sizeBytes)})"
                  reloadInstances(null)
                }
            }
          },
          onClone = {
            scope.launch {
              workspaceManager.cloneInstance(inst.id)?.let { cloned ->
                statusBanner = "Cloned ${cloned.name}"
                reloadInstances(null)
              }
            }
          },
          onDelete = {
            scope.launch {
              workspaceManager.deleteInstance(inst.id)
              sessions.remove(inst.id)
              statusBanner = "Deleted ${inst.name}"
              reloadInstances(null)
            }
          },
          onGuide = { guideTarget = inst.profile to false },
        )
      }
    }
  }

  if (showCreateDialog) {
    CreateVmDialog(
      onDismiss = { showCreateDialog = false },
      onCreate = { name, profile, ramMb, storageMb, netIsolated ->
        showCreateDialog = false
        scope.launch {
          val created = workspaceManager.createInstance(
            name = name,
            profile = profile,
            ramLimitMb = ramMb,
            storageLimitMb = storageMb,
            networkIsolated = netIsolated,
          )
          statusBanner = "Created ${created.name}"
          reloadInstances(null)
        }
      },
    )
  }

  val activeGuide = guideTarget
  if (activeGuide != null) {
    val (guideProfile, isBootedGuide) = activeGuide
    VmProfileGuideDialog(
      profile = guideProfile,
      isBooted = isBootedGuide && activeInstance != null,
      onTryCommand = if (isBootedGuide && activeInstance != null) {
        { cmdText ->
          val sess = sessions[activeInstance.id] ?: commandExecutor.createInitialSession(activeInstance)
          scope.launch {
            val outcome = commandExecutor.execute(activeInstance, sess, cmdText, offlineMode)
            sessions[activeInstance.id] = outcome.updatedSession
            activeSubTab = ActiveVmSubTab.CONSOLE
            if (outcome.filesystemChanged) {
              refreshVmDetails(activeInstance.id)
              reloadInstances(activeInstance.id)
            }
          }
        }
      } else null,
      onOpenSetupKits = onOpenSetupKits,
      onDismiss = { guideTarget = null },
    )
  }

  val inspectTarget = inspectedFile
  if (inspectTarget != null) {
    FileInspectionDialog(
      inspection = inspectTarget,
      onCopyHash = { onCopyText("SHA-256", inspectTarget.sha256) },
      onDismiss = { inspectedFile = null },
    )
  }
}

@Composable
private fun VmInstanceCard(
  instance: VmInstance,
  onBoot: () -> Unit,
  onStop: () -> Unit,
  onSnapshot: () -> Unit,
  onClone: () -> Unit,
  onDelete: () -> Unit,
  onGuide: () -> Unit,
) {
  val palette = LocalIntegrityColors.current
  val icon: ImageVector = when (instance.profile) {
    VmProfileType.ANDROID -> Icons.Filled.Android
    VmProfileType.LINUX -> Icons.Filled.Terminal
    VmProfileType.WINDOWS -> Icons.Filled.DeveloperBoard
    VmProfileType.SCRATCH -> Icons.Filled.Terminal
  }
  val statusColor = if (instance.isRunning) palette.pass else MaterialTheme.colorScheme.onSurfaceVariant
  val statusBg = if (instance.isRunning) palette.passContainer else MaterialTheme.colorScheme.surfaceContainerHigh

  Surface(
    color = MaterialTheme.colorScheme.surfaceContainer,
    shape = RoundedCornerShape(16.dp),
    border = BorderStroke(
      width = 1.dp,
      color = if (instance.isRunning) palette.pass.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant,
    ),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("vm_instance_${instance.id}"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Box(
          modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (instance.isRunning) palette.passContainer else MaterialTheme.colorScheme.primaryContainer),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (instance.isRunning) palette.pass else MaterialTheme.colorScheme.onPrimaryContainer,
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = instance.name,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = instance.profile.label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Surface(
          color = statusBg,
          shape = RoundedCornerShape(999.dp),
        ) {
          Text(
            text = if (instance.isRunning) "RUNNING" else "STOPPED",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = statusColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        MiniBadge("${instance.fileCount} files")
        MiniBadge(formatVmBytes(instance.diskUsedBytes))
        MiniBadge("${instance.snapshotCount} snapshots")
        MiniBadge("${instance.ramLimitMb} MB quota")
        if (instance.networkIsolated) {
          MiniBadge("Network Locked")
        }
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        GuardButton(
          onClick = onBoot,
          modifier = Modifier.testTag("vm_boot_${instance.id}"),
        ) {
          Icon(
            imageVector = Icons.Filled.PlayArrow,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(4.dp))
          ButtonLabel(if (instance.isRunning) "Open Console" else "Boot VM")
        }
        if (instance.isRunning) {
          GuardOutlinedButton(
            onClick = onStop,
            modifier = Modifier.testTag("vm_stop_${instance.id}"),
          ) {
            Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            ButtonLabel("Stop")
          }
        }
        GuardIconButton(
          onClick = onGuide,
          modifier = Modifier.testTag("vm_guide_${instance.id}"),
        ) {
          Icon(Icons.Filled.MenuBook, contentDescription = "VM Guide", tint = MaterialTheme.colorScheme.primary)
        }
        GuardIconButton(
          onClick = onSnapshot,
          modifier = Modifier.testTag("vm_snap_${instance.id}"),
        ) {
          Icon(Icons.Filled.CameraAlt, contentDescription = "Save snapshot")
        }
        GuardIconButton(
          onClick = onClone,
          modifier = Modifier.testTag("vm_clone_${instance.id}"),
        ) {
          Icon(Icons.Filled.FileCopy, contentDescription = "Clone VM")
        }
        GuardIconButton(
          onClick = onDelete,
          modifier = Modifier.testTag("vm_delete_${instance.id}"),
        ) {
          Icon(
            imageVector = Icons.Filled.DeleteOutline,
            contentDescription = "Delete VM",
            tint = palette.fail,
          )
        }
      }
    }
  }
}

@Composable
private fun ActiveVmPanel(
  instance: VmInstance,
  session: VmSessionState,
  activeSubTab: ActiveVmSubTab,
  offlineMode: Boolean,
  browserPath: String,
  fsEntries: List<VmFsEntry>,
  snapshots: List<VmSnapshotInfo>,
  busy: Boolean,
  promptText: String,
  onSelectSubTab: (ActiveVmSubTab) -> Unit,
  onOpenGuide: () -> Unit,
  onOpenSetupKits: () -> Unit,
  onCloseConsole: () -> Unit,
  onStopVm: () -> Unit,
  onToggleNetworkIsolation: () -> Unit,
  onRunCommand: (String) -> Unit,
  onCopyTranscript: () -> Unit,
  onImportFile: () -> Unit,
  onInspectModel: (VmFileInspection) -> Unit,
  onResetFilesystem: () -> Unit,
  onFilesystemMutated: () -> Unit,
  workspaceManager: VmWorkspaceManager,
  commandExecutor: VmCommandExecutor,
  onNavigateFolder: (String) -> Unit,
  onInspectFile: (String) -> Unit,
  onDeleteFile: (VmFsEntry) -> Unit,
  onCreateSnapshot: () -> Unit,
  onRestoreSnapshot: (VmSnapshotInfo) -> Unit,
  onDeleteSnapshot: (VmSnapshotInfo) -> Unit,
) {
  val palette = LocalIntegrityColors.current
  var cmdInput by remember(instance.id) { mutableStateOf("") }
  var historyIdx by remember(instance.id) { mutableIntStateOf(-1) }
  val consoleScroll = rememberLazyListState()

  LaunchedEffect(session.lines.size) {
    if (session.lines.isNotEmpty()) {
      consoleScroll.animateScrollToItem(session.lines.lastIndex)
    }
  }

  Surface(
    color = MaterialTheme.colorScheme.surfaceContainer,
    shape = RoundedCornerShape(18.dp),
    border = BorderStroke(1.dp, palette.pass.copy(alpha = 0.45f)),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("vm_active_panel"),
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      // VM Header Bar
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = instance.name,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "${instance.profile.shortLabel} Sandbox • Isolated FS${if (offlineMode) " • Offline" else ""}",
            style = MaterialTheme.typography.labelSmall,
            color = palette.pass,
          )
        }
        GuardIconButton(
          onClick = onOpenGuide,
          modifier = Modifier.testTag("vm_active_guide_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.MenuBook,
            contentDescription = "VM Guide",
            tint = MaterialTheme.colorScheme.primary,
          )
        }
        GuardIconButton(
          onClick = onToggleNetworkIsolation,
          modifier = Modifier.testTag("vm_net_lock_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Lock,
            contentDescription = if (instance.networkIsolated) "Network isolated" else "Network allowed",
            tint = if (instance.networkIsolated) palette.pass else palette.warn,
          )
        }
        GuardOutlinedButton(
          onClick = onStopVm,
          modifier = Modifier.testTag("vm_active_stop_button"),
        ) {
          ButtonLabel("Stop")
        }
        GuardIconButton(
          onClick = onCloseConsole,
          modifier = Modifier.testTag("vm_close_console_button"),
        ) {
          Icon(Icons.Filled.Close, contentDescription = "Back to VM list")
        }
      }

      // Sub-tab bar
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        ActiveVmSubTab.entries.forEach { tab ->
          FilterChip(
            selected = activeSubTab == tab,
            onClick = { onSelectSubTab(tab) },
            label = { Text(tab.label, maxLines = 1, softWrap = false) },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
              selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
            modifier = Modifier.testTag("vm_subtab_${tab.name.lowercase(Locale.US)}"),
          )
        }
      }

      when (activeSubTab) {
        ActiveVmSubTab.GUI -> {
          VmGraphicalEmulator(
            instance = instance,
            session = session,
            workspaceManager = workspaceManager,
            commandExecutor = commandExecutor,
            offlineMode = offlineMode,
            snapshots = snapshots,
            onRunCommand = onRunCommand,
            onImportFile = onImportFile,
            onInspectFile = onInspectModel,
            onToggleNetworkIsolation = onToggleNetworkIsolation,
            onCreateSnapshot = onCreateSnapshot,
            onRestoreSnapshot = onRestoreSnapshot,
            onResetFilesystem = onResetFilesystem,
            onFilesystemMutated = onFilesystemMutated,
            onOpenSetupKits = onOpenSetupKits,
          )
        }

        ActiveVmSubTab.CONSOLE -> {
          val quickCommands = remember(instance.profile) {
            when (instance.profile) {
              VmProfileType.WINDOWS -> listOf("help", "zip2apk", "dir", "systeminfo", "ps", "ifconfig", "calc (12*8)+sqrt(64)", "hexdump /etc/sandbox.conf", "free", "df", "dryrun", "nettest", "cls")
              else -> listOf("help", "zip2apk", "ls -la", "tree", "ps", "ifconfig", "calc (12*8)+sqrt(64)", "hexdump /etc/sandbox.conf", "free -h", "df -h", "dryrun", "run check.sh", "nettest", "clear")
            }
          }

          // Quick command chips
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            quickCommands.forEach { qc ->
              Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                  .clickable { onRunCommand(qc) }
                  .testTag("vm_quick_${qc.replace(' ', '_')}"),
              ) {
                Text(
                  text = qc,
                  fontFamily = FontFamily.Monospace,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                )
              }
            }
          }

          // Dark Terminal Viewport
          Surface(
            color = Color(0xFF0D1117),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, Color(0xFF30363D)),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 240.dp, max = 340.dp),
          ) {
            LazyColumn(
              state = consoleScroll,
              modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              items(session.lines, key = { it.id }) { ln ->
                val color = when (ln.kind) {
                  TerminalLineKind.PROMPT -> Color(0xFF58A6FF)
                  TerminalLineKind.SUCCESS -> Color(0xFF3FB950)
                  TerminalLineKind.WARN -> Color(0xFFD29922)
                  TerminalLineKind.ERROR -> Color(0xFFF85149)
                  TerminalLineKind.INFO -> Color(0xFF8B949E)
                  TerminalLineKind.OUTPUT -> Color(0xFFE6EDF3)
                }
                Text(
                  text = ln.text.ifEmpty { " " },
                  fontFamily = FontFamily.Monospace,
                  fontSize = 12.sp,
                  lineHeight = 16.sp,
                  color = color,
                )
              }
            }
          }

          // Input Row
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            OutlinedTextField(
              value = cmdInput,
              onValueChange = { cmdInput = it },
              singleLine = true,
              label = { Text(promptText, maxLines = 1, overflow = TextOverflow.Ellipsis) },
              placeholder = { Text("Type command…") },
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
              keyboardActions = KeyboardActions(
                onSend = {
                  val toRun = cmdInput.trim()
                  if (toRun.isNotEmpty()) {
                    onRunCommand(toRun)
                    cmdInput = ""
                    historyIdx = -1
                  }
                },
              ),
              modifier = Modifier
                .weight(1f)
                .testTag("vm_command_input"),
            )
            GuardIconButton(
              onClick = {
                val toRun = cmdInput.trim()
                if (toRun.isNotEmpty()) {
                  onRunCommand(toRun)
                  cmdInput = ""
                  historyIdx = -1
                }
              },
              modifier = Modifier.testTag("vm_command_send"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.Send,
                contentDescription = "Run command",
                tint = MaterialTheme.colorScheme.primary,
              )
            }
          }

          // History + Copy + Import Actions
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            GuardIconButton(
              onClick = {
                val h = session.commandHistory
                if (h.isNotEmpty()) {
                  historyIdx = if (historyIdx < 0) h.lastIndex else (historyIdx - 1).coerceAtLeast(0)
                  cmdInput = h[historyIdx]
                }
              },
              modifier = Modifier.testTag("vm_history_prev"),
            ) {
              Icon(Icons.Filled.ArrowUpward, contentDescription = "Previous command")
            }
            GuardIconButton(
              onClick = {
                val h = session.commandHistory
                if (h.isNotEmpty() && historyIdx >= 0) {
                  if (historyIdx >= h.lastIndex) {
                    historyIdx = -1
                    cmdInput = ""
                  } else {
                    historyIdx++
                    cmdInput = h[historyIdx]
                  }
                }
              },
              modifier = Modifier.testTag("vm_history_next"),
            ) {
              Icon(Icons.Filled.ArrowDownward, contentDescription = "Next command")
            }
            GuardOutlinedButton(
              onClick = onImportFile,
              enabled = !busy,
              modifier = Modifier.testTag("vm_import_file_button"),
            ) {
              Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              ButtonLabel("Import APK/File")
            }
            GuardOutlinedButton(
              onClick = onCopyTranscript,
              modifier = Modifier.testTag("vm_copy_console_button"),
            ) {
              Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              ButtonLabel("Copy Log")
            }
          }
        }

        ActiveVmSubTab.FILES -> {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "Path: $browserPath",
              fontFamily = FontFamily.Monospace,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.weight(1f),
            )
            if (browserPath != "/") {
              TextButton(
                onClick = {
                  val parent = browserPath.trimEnd('/').substringBeforeLast('/').ifEmpty { "/" }
                  onNavigateFolder(parent)
                },
              ) {
                Text("Up")
              }
            }
            GuardOutlinedButton(
              onClick = onImportFile,
              enabled = !busy,
              modifier = Modifier.testTag("vm_files_import_button"),
            ) {
              Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              ButtonLabel("Import")
            }
          }

          if (fsEntries.isEmpty()) {
            Text(
              text = "Folder is empty. Import an APK/file or create files in the Console.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(vertical = 12.dp),
            )
          } else {
            fsEntries.forEach { entry ->
              Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable {
                    if (entry.isDirectory) onNavigateFolder(entry.virtualPath)
                    else onInspectFile(entry.virtualPath)
                  },
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(
                    imageVector = if (entry.isDirectory) Icons.Filled.Folder else Icons.AutoMirrored.Filled.InsertDriveFile,
                    contentDescription = null,
                    tint = if (entry.isDirectory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                  )
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = entry.name,
                      style = MaterialTheme.typography.bodySmall,
                      fontWeight = FontWeight.Medium,
                      color = MaterialTheme.colorScheme.onSurface,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = if (entry.isDirectory) "Folder" else formatVmBytes(entry.sizeBytes),
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  GuardIconButton(
                    onClick = { onDeleteFile(entry) },
                    modifier = Modifier.testTag("vm_del_file_${entry.name}"),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.DeleteOutline,
                      contentDescription = "Delete ${entry.name}",
                      tint = palette.fail,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                }
              }
            }
          }
        }

        ActiveVmSubTab.SNAPSHOTS -> {
          GuardButton(
            onClick = onCreateSnapshot,
            enabled = !busy,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("vm_create_snapshot_button"),
          ) {
            Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            ButtonLabel("Save ZIP Snapshot")
          }
          if (snapshots.isEmpty()) {
            Text(
              text = "No snapshots saved yet. Create one before testing changes or importing files.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          } else {
            snapshots.forEach { snap ->
              val dateText = remember(snap.createdAt) {
                DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(snap.createdAt))
              }
              Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.padding(10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = snap.label,
                      style = MaterialTheme.typography.bodySmall,
                      fontWeight = FontWeight.SemiBold,
                      color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                      text = "$dateText • ${formatVmBytes(snap.sizeBytes)}",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  GuardOutlinedButton(
                    onClick = { onRestoreSnapshot(snap) },
                    enabled = !busy,
                    modifier = Modifier.testTag("vm_restore_${snap.id}"),
                  ) {
                    Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    ButtonLabel("Restore")
                  }
                  GuardIconButton(
                    onClick = { onDeleteSnapshot(snap) },
                    modifier = Modifier.testTag("vm_del_snap_${snap.id}"),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.DeleteOutline,
                      contentDescription = "Delete snapshot",
                      tint = palette.fail,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun CreateVmDialog(
  onDismiss: () -> Unit,
  onCreate: (String, VmProfileType, Int, Int, Boolean) -> Unit,
) {
  var name by remember { mutableStateOf("") }
  var profile by remember { mutableStateOf(VmProfileType.LINUX) }
  var networkIsolated by remember { mutableStateOf(true) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Create Built-In Sandbox") },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Sandbox Name") },
          placeholder = { Text("e.g. APK Test Box") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Text("Profile", style = MaterialTheme.typography.labelLarge)
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          VmProfileType.entries.forEach { p ->
            FilterChip(
              selected = profile == p,
              onClick = { profile = p },
              label = { Text(p.shortLabel) },
            )
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text("Isolate Network", style = MaterialTheme.typography.bodyMedium)
          Switch(checked = networkIsolated, onCheckedChange = { networkIsolated = it })
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = {
          onCreate(name, profile, profile.defaultRamMb, profile.defaultStorageMb, networkIsolated)
        },
      ) {
        Text("Create")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

@Composable
private fun FileInspectionDialog(
  inspection: VmFileInspection,
  onCopyHash: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = inspection.fileName,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text("Type: ${inspection.detectedType}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
        Text("Path: ${inspection.virtualPath}", style = MaterialTheme.typography.bodySmall)
        Text("Size: ${formatVmBytes(inspection.sizeBytes)} (${inspection.sizeBytes} bytes)", style = MaterialTheme.typography.bodySmall)
        Text(
          text = "SHA-256: ${inspection.sha256}",
          style = MaterialTheme.typography.labelSmall,
          fontFamily = FontFamily.Monospace,
        )
        if (inspection.isArchive) {
          Spacer(Modifier.height(4.dp))
          Text(
            text = "Archive entries (${inspection.archiveEntryCount}):",
            style = MaterialTheme.typography.labelLarge,
          )
          inspection.archiveHighlights.forEach { entry ->
            Text(
              text = "• $entry",
              style = MaterialTheme.typography.labelSmall,
              fontFamily = FontFamily.Monospace,
            )
          }
        }
        if (!inspection.textPreview.isNullOrBlank()) {
          Spacer(Modifier.height(4.dp))
          Text("Preview:", style = MaterialTheme.typography.labelLarge)
          Surface(
            color = Color(0xFF0D1117),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = inspection.textPreview,
              style = MaterialTheme.typography.labelSmall,
              fontFamily = FontFamily.Monospace,
              color = Color(0xFFE6EDF3),
              modifier = Modifier.padding(8.dp),
            )
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onCopyHash) { Text("Copy SHA-256") }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Close") }
    },
  )
}

@Composable
private fun MiniBadge(text: String) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    shape = RoundedCornerShape(999.dp),
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 1,
      softWrap = false,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
    )
  }
}

private fun formatVmBytes(bytes: Long): String {
  if (bytes < 1024L) return "$bytes B"
  val kb = bytes / 1024.0
  if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
  val mb = kb / 1024.0
  if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
  return String.format(Locale.US, "%.2f GB", mb / 1024.0)
}
