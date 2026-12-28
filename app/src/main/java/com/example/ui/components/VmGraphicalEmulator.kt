package com.example.ui.components

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.vm.TerminalLineKind
import com.example.core.vm.VmCommandExecutor
import com.example.core.vm.VmFileInspection
import com.example.core.vm.VmFsEntry
import com.example.core.vm.VmInstance
import com.example.core.vm.VmProfileType
import com.example.core.vm.VmSessionState
import com.example.core.vm.VmSnapshotInfo
import com.example.core.vm.VmWorkspaceManager
import java.io.File
import java.net.NetworkInterface
import java.security.MessageDigest
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class EmulatorAppId(val label: String) {
  HOME("Desktop"),
  FILES("Files"),
  TERMINAL("Terminal"),
  APK_LAB("APK Lab"),
  EDITOR("Code Pad"),
  BROWSER("Web Test"),
  CRYPTO_CALC("Crypto Calc"),
  NET_FIREWALL("Net Firewall"),
  SYS_MON("Monitor"),
  GUIDE("VM Guide"),
  SETTINGS("VM Config"),
}

private data class HostAppEntry(
  val label: String,
  val packageName: String,
  val versionName: String,
)

@Composable
fun VmGraphicalEmulator(
  instance: VmInstance,
  session: VmSessionState,
  workspaceManager: VmWorkspaceManager,
  commandExecutor: VmCommandExecutor,
  offlineMode: Boolean,
  snapshots: List<VmSnapshotInfo>,
  onRunCommand: (String) -> Unit,
  onImportFile: () -> Unit,
  onInspectFile: (VmFileInspection) -> Unit,
  onToggleNetworkIsolation: () -> Unit,
  onCreateSnapshot: () -> Unit,
  onRestoreSnapshot: (VmSnapshotInfo) -> Unit,
  onResetFilesystem: () -> Unit,
  onFilesystemMutated: () -> Unit,
  onOpenSetupKits: (() -> Unit)? = null,
) {
  var isFullScreen by remember(instance.id) { mutableStateOf(false) }
  var activeApp by remember(instance.id) { mutableStateOf(EmulatorAppId.HOME) }
  var openWindows by remember(instance.id) { mutableStateOf(listOf(EmulatorAppId.TERMINAL)) }
  var guestDarkTheme by remember(instance.id) { mutableStateOf(true) }
  var showQuickPanel by remember(instance.id) { mutableStateOf(false) }
  var showRecents by remember(instance.id) { mutableStateOf(false) }
  var appDrawerOpen by remember(instance.id) { mutableStateOf(false) }
  var currentDir by remember(instance.id) { mutableStateOf("/home/user") }
  var editorFilePath by remember(instance.id) { mutableStateOf("/home/user/check.sh") }
  var editorContent by remember(instance.id) { mutableStateOf("") }
  var editorStatus by remember(instance.id) { mutableStateOf<String?>(null) }

  if (isFullScreen) {
    Dialog(
      onDismissRequest = { isFullScreen = false },
      properties = DialogProperties(
        usePlatformDefaultWidth = false,
        decorFitsSystemWindows = false,
      ),
    ) {
      BackHandler { isFullScreen = false }
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(Color(0xFF06090F))
          .windowInsetsPadding(WindowInsets.safeDrawing)
          .padding(6.dp),
      ) {
        VmEmulatorChassis(
          instance = instance,
          session = session,
          workspaceManager = workspaceManager,
          commandExecutor = commandExecutor,
          offlineMode = offlineMode,
          snapshots = snapshots,
          isFullScreen = true,
          activeApp = activeApp,
          openWindows = openWindows,
          guestDarkTheme = guestDarkTheme,
          showQuickPanel = showQuickPanel,
          showRecents = showRecents,
          appDrawerOpen = appDrawerOpen,
          currentDir = currentDir,
          editorFilePath = editorFilePath,
          editorContent = editorContent,
          editorStatus = editorStatus,
          onToggleFullScreen = { isFullScreen = false },
          onSetActiveApp = { activeApp = it },
          onSetOpenWindows = { openWindows = it },
          onToggleGuestTheme = { guestDarkTheme = !guestDarkTheme },
          onSetShowQuickPanel = { showQuickPanel = it },
          onSetShowRecents = { showRecents = it },
          onSetAppDrawerOpen = { appDrawerOpen = it },
          onSetCurrentDir = { currentDir = it },
          onSetEditorFilePath = { editorFilePath = it },
          onSetEditorContent = { editorContent = it },
          onSetEditorStatus = { editorStatus = it },
          onRunCommand = onRunCommand,
          onImportFile = onImportFile,
          onInspectFile = onInspectFile,
          onToggleNetworkIsolation = onToggleNetworkIsolation,
          onCreateSnapshot = onCreateSnapshot,
          onRestoreSnapshot = onRestoreSnapshot,
          onResetFilesystem = onResetFilesystem,
          onFilesystemMutated = onFilesystemMutated,
          onOpenSetupKits = onOpenSetupKits?.let { cb ->
            {
              isFullScreen = false
              cb()
            }
          },
        )
      }
    }
  } else {
    VmEmulatorChassis(
      instance = instance,
      session = session,
      workspaceManager = workspaceManager,
      commandExecutor = commandExecutor,
      offlineMode = offlineMode,
      snapshots = snapshots,
      isFullScreen = false,
      activeApp = activeApp,
      openWindows = openWindows,
      guestDarkTheme = guestDarkTheme,
      showQuickPanel = showQuickPanel,
      showRecents = showRecents,
      appDrawerOpen = appDrawerOpen,
      currentDir = currentDir,
      editorFilePath = editorFilePath,
      editorContent = editorContent,
      editorStatus = editorStatus,
      onToggleFullScreen = { isFullScreen = true },
      onSetActiveApp = { activeApp = it },
      onSetOpenWindows = { openWindows = it },
      onToggleGuestTheme = { guestDarkTheme = !guestDarkTheme },
      onSetShowQuickPanel = { showQuickPanel = it },
      onSetShowRecents = { showRecents = it },
      onSetAppDrawerOpen = { appDrawerOpen = it },
      onSetCurrentDir = { currentDir = it },
      onSetEditorFilePath = { editorFilePath = it },
      onSetEditorContent = { editorContent = it },
      onSetEditorStatus = { editorStatus = it },
      onRunCommand = onRunCommand,
      onImportFile = onImportFile,
      onInspectFile = onInspectFile,
      onToggleNetworkIsolation = onToggleNetworkIsolation,
      onCreateSnapshot = onCreateSnapshot,
      onRestoreSnapshot = onRestoreSnapshot,
      onResetFilesystem = onResetFilesystem,
      onFilesystemMutated = onFilesystemMutated,
      onOpenSetupKits = onOpenSetupKits,
    )
  }
}

@Composable
private fun VmEmulatorChassis(
  instance: VmInstance,
  session: VmSessionState,
  workspaceManager: VmWorkspaceManager,
  commandExecutor: VmCommandExecutor,
  offlineMode: Boolean,
  snapshots: List<VmSnapshotInfo>,
  isFullScreen: Boolean,
  activeApp: EmulatorAppId,
  openWindows: List<EmulatorAppId>,
  guestDarkTheme: Boolean,
  showQuickPanel: Boolean,
  showRecents: Boolean,
  appDrawerOpen: Boolean,
  currentDir: String,
  editorFilePath: String,
  editorContent: String,
  editorStatus: String?,
  onToggleFullScreen: () -> Unit,
  onSetActiveApp: (EmulatorAppId) -> Unit,
  onSetOpenWindows: (List<EmulatorAppId>) -> Unit,
  onToggleGuestTheme: () -> Unit,
  onSetShowQuickPanel: (Boolean) -> Unit,
  onSetShowRecents: (Boolean) -> Unit,
  onSetAppDrawerOpen: (Boolean) -> Unit,
  onSetCurrentDir: (String) -> Unit,
  onSetEditorFilePath: (String) -> Unit,
  onSetEditorContent: (String) -> Unit,
  onSetEditorStatus: (String?) -> Unit,
  onRunCommand: (String) -> Unit,
  onImportFile: () -> Unit,
  onInspectFile: (VmFileInspection) -> Unit,
  onToggleNetworkIsolation: () -> Unit,
  onCreateSnapshot: () -> Unit,
  onRestoreSnapshot: (VmSnapshotInfo) -> Unit,
  onResetFilesystem: () -> Unit,
  onFilesystemMutated: () -> Unit,
  onOpenSetupKits: (() -> Unit)?,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var dirEntries by remember(instance.id) { mutableStateOf<List<VmFsEntry>>(emptyList()) }

  val batteryPct = remember {
    val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    val pct = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
    if (pct in 0..100) pct else {
      val sticky = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
      val lvl = sticky?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
      val scale = sticky?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
      if (lvl >= 0 && scale > 0) (lvl * 100) / scale else 85
    }
  }
  val clockStr = remember(activeApp, session.lines.size) {
    DateFormat.getTimeInstance(DateFormat.SHORT).format(Date())
  }

  fun openApp(app: EmulatorAppId) {
    onSetActiveApp(app)
    onSetShowQuickPanel(false)
    onSetShowRecents(false)
    onSetAppDrawerOpen(false)
    if (app != EmulatorAppId.HOME && app !in openWindows) {
      onSetOpenWindows((openWindows + app).takeLast(6))
    }
  }

  suspend fun reloadDir() {
    dirEntries = workspaceManager.listDirectory(instance.id, currentDir)
  }

  suspend fun loadEditorFile(vPath: String) {
    val file = workspaceManager.resolveSafeFile(instance.id, "/", vPath)
    onSetEditorFilePath(vPath)
    onSetEditorContent(
      if (file != null && file.exists() && file.isFile && file.length() <= 64_000L) {
        withContext(Dispatchers.IO) { runCatching { file.readText(Charsets.UTF_8) }.getOrDefault("") }
      } else "",
    )
  }

  LaunchedEffect(instance.id, currentDir, activeApp, session.lines.size) {
    reloadDir()
  }

  LaunchedEffect(instance.id) {
    if (editorContent.isEmpty()) {
      loadEditorFile("/home/user/check.sh")
    }
  }

  val frameBg = when (instance.profile) {
    VmProfileType.ANDROID -> if (guestDarkTheme) {
      Brush.verticalGradient(listOf(Color(0xFF0A1628), Color(0xFF102A43), Color(0xFF09131F)))
    } else {
      Brush.verticalGradient(listOf(Color(0xFFE0F2FE), Color(0xFFF0F9FF), Color(0xFFE2E8F0)))
    }
    VmProfileType.LINUX, VmProfileType.SCRATCH -> {
      Brush.linearGradient(listOf(Color(0xFF1A102B), Color(0xFF0E2942), Color(0xFF0D1B2A)))
    }
    VmProfileType.WINDOWS -> {
      Brush.linearGradient(listOf(Color(0xFF09203F), Color(0xFF1B4B72), Color(0xFF0D2B45)))
    }
  }
  val textOnWallpaper = if (instance.profile == VmProfileType.ANDROID && !guestDarkTheme) {
    Color(0xFF0F172A)
  } else {
    Color(0xFFF8FAFC)
  }

  // Outer Device/Monitor Bezel
  Surface(
    color = Color(0xFF090D14),
    shape = RoundedCornerShape(if (instance.profile == VmProfileType.ANDROID) 26.dp else 16.dp),
    border = BorderStroke(
      width = 2.dp,
      color = if (instance.profile == VmProfileType.ANDROID) Color(0xFF334155) else Color(0xFF2B3A4E),
    ),
    modifier = (if (isFullScreen) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
      .testTag("vm_graphical_frame_${instance.id}"),
  ) {
    Column(
      modifier = (if (isFullScreen) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
        .background(frameBg),
    ) {
      // TOP BAR (Android Status Bar OR Linux Top Panel OR Windows Window Header)
      when (instance.profile) {
        VmProfileType.ANDROID -> {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .background(Color.Black.copy(alpha = 0.35f))
              .clickable { onSetShowQuickPanel(!showQuickPanel) }
              .padding(start = 14.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "$clockStr  •  Android Sandbox",
              color = Color.White,
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.SemiBold,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
              Icon(
                imageVector = if (instance.networkIsolated || offlineMode) Icons.Filled.WifiOff else Icons.Filled.Shield,
                contentDescription = null,
                tint = if (instance.networkIsolated || offlineMode) Color(0xFFFBBF24) else Color(0xFF34D399),
                modifier = Modifier.size(14.dp),
              )
              Spacer(Modifier.width(4.dp))
              Icon(Icons.Filled.BatteryFull, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
              Text("$batteryPct%", color = Color.White, style = MaterialTheme.typography.labelSmall)
              GuardIconButton(
                onClick = { openApp(EmulatorAppId.GUIDE) },
                modifier = Modifier.testTag("emu_open_guide_button"),
              ) {
                Icon(Icons.Filled.MenuBook, contentDescription = "Open VM Guide", tint = Color(0xFF93C5FD), modifier = Modifier.size(18.dp))
              }
              GuardIconButton(
                onClick = onToggleFullScreen,
                modifier = Modifier.testTag("emu_fullscreen_toggle"),
              ) {
                Icon(
                  imageVector = if (isFullScreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                  contentDescription = if (isFullScreen) "Exit full screen" else "Full screen",
                  tint = Color.White,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
          }
          AnimatedVisibility(visible = showQuickPanel) {
            Surface(
              color = Color(0xFF111827).copy(alpha = 0.96f),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                  text = "Quick Emulator Controls (tap status bar to close)",
                  style = MaterialTheme.typography.labelSmall,
                  color = Color(0xFF94A3B8),
                )
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  FilterChip(
                    selected = instance.networkIsolated,
                    onClick = onToggleNetworkIsolation,
                    label = { Text(if (instance.networkIsolated) "Net Locked" else "Net Open") },
                  )
                  FilterChip(
                    selected = guestDarkTheme,
                    onClick = onToggleGuestTheme,
                    label = { Text(if (guestDarkTheme) "Dark UI" else "Light UI") },
                  )
                  FilterChip(
                    selected = false,
                    onClick = onCreateSnapshot,
                    label = { Text("Snapshot") },
                  )
                  FilterChip(
                    selected = false,
                    onClick = { openApp(EmulatorAppId.GUIDE) },
                    label = { Text("VM Guide") },
                  )
                  FilterChip(
                    selected = false,
                    onClick = { openApp(EmulatorAppId.SETTINGS) },
                    label = { Text("VM Config") },
                  )
                }
              }
            }
          }
        }

        VmProfileType.LINUX, VmProfileType.SCRATCH -> {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .background(Color(0xFF0B0F17).copy(alpha = 0.88f))
              .padding(start = 10.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
              Surface(
                color = Color(0xFF2563EB),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.clickable { onSetShowQuickPanel(!showQuickPanel) },
              ) {
                Text(
                  text = "Apps",
                  color = Color.White,
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
              }
              Text(
                text = instance.name,
                color = Color(0xFFE2E8F0),
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
              Icon(
                imageVector = if (instance.networkIsolated || offlineMode) Icons.Filled.WifiOff else Icons.Filled.Lock,
                contentDescription = null,
                tint = if (instance.networkIsolated) Color(0xFF34D399) else Color(0xFFFBBF24),
                modifier = Modifier.size(14.dp),
              )
              Spacer(Modifier.width(4.dp))
              Text(clockStr, color = Color(0xFFE2E8F0), style = MaterialTheme.typography.labelSmall)
              GuardIconButton(
                onClick = { openApp(EmulatorAppId.GUIDE) },
                modifier = Modifier.testTag("emu_open_guide_button"),
              ) {
                Icon(Icons.Filled.MenuBook, contentDescription = "Open VM Guide", tint = Color(0xFF93C5FD), modifier = Modifier.size(18.dp))
              }
              GuardIconButton(
                onClick = onToggleFullScreen,
                modifier = Modifier.testTag("emu_fullscreen_toggle"),
              ) {
                Icon(
                  imageVector = if (isFullScreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                  contentDescription = if (isFullScreen) "Exit full screen" else "Full screen",
                  tint = Color.White,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
          }
        }

        VmProfileType.WINDOWS -> {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .background(Color(0xFF0A1220).copy(alpha = 0.85f))
              .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "${instance.name} • Windows Sandbox",
              color = Color(0xFFE2E8F0),
              style = MaterialTheme.typography.labelSmall,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = if (instance.networkIsolated || offlineMode) "Air-Gapped" else "App Policy",
                color = Color(0xFF38BDF8),
                style = MaterialTheme.typography.labelSmall,
              )
              GuardIconButton(
                onClick = { openApp(EmulatorAppId.GUIDE) },
                modifier = Modifier.testTag("emu_open_guide_button"),
              ) {
                Icon(Icons.Filled.MenuBook, contentDescription = "Open VM Guide", tint = Color(0xFF93C5FD), modifier = Modifier.size(18.dp))
              }
              GuardIconButton(
                onClick = onToggleFullScreen,
                modifier = Modifier.testTag("emu_fullscreen_toggle"),
              ) {
                Icon(
                  imageVector = if (isFullScreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                  contentDescription = if (isFullScreen) "Exit full screen" else "Full screen",
                  tint = Color.White,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
          }
        }
      }

      // MAIN WORKSPACE BODY (expands full screen in Dialog, constrained inside LazyColumn otherwise)
      val workspaceModifier = if (isFullScreen) {
        Modifier
          .fillMaxWidth()
          .weight(1f)
          .padding(10.dp)
      } else {
        Modifier
          .fillMaxWidth()
          .heightIn(min = 390.dp, max = 460.dp)
          .padding(10.dp)
      }
      Box(modifier = workspaceModifier) {
        when {
          showRecents -> {
            RecentsSwitcherPane(
              openWindows = openWindows,
              onSelect = { openApp(it) },
              onCloseWindow = { w ->
                onSetOpenWindows(openWindows.filterNot { it == w })
                if (activeApp == w) onSetActiveApp(EmulatorAppId.HOME)
              },
              onDismiss = { onSetShowRecents(false) },
            )
          }

          activeApp == EmulatorAppId.HOME -> {
            when (instance.profile) {
              VmProfileType.ANDROID -> AndroidHomeLauncher(
                instance = instance,
                textOnWallpaper = textOnWallpaper,
                appDrawerOpen = appDrawerOpen,
                isFullScreen = isFullScreen,
                onToggleDrawer = { onSetAppDrawerOpen(!appDrawerOpen) },
                onOpenApp = ::openApp,
              )
              VmProfileType.LINUX, VmProfileType.SCRATCH -> DesktopIconsWorkspace(
                isWindows = false,
                isFullScreen = isFullScreen,
                instance = instance,
                onOpenApp = ::openApp,
              )
              VmProfileType.WINDOWS -> DesktopIconsWorkspace(
                isWindows = true,
                isFullScreen = isFullScreen,
                instance = instance,
                onOpenApp = ::openApp,
              )
            }
          }

          else -> {
            // Active GUI Application Window
            Surface(
              color = if (instance.profile == VmProfileType.ANDROID && !guestDarkTheme) Color.White else Color(0xFF111827),
              shape = RoundedCornerShape(14.dp),
              border = BorderStroke(1.dp, Color(0xFF334155)),
              modifier = if (isFullScreen) {
                Modifier.fillMaxSize()
              } else {
                Modifier
                  .fillMaxWidth()
                  .heightIn(min = 370.dp, max = 440.dp)
              },
            ) {
              val windowText = if (instance.profile == VmProfileType.ANDROID && !guestDarkTheme) {
                Color(0xFF0F172A)
              } else {
                Color(0xFFF1F5F9)
              }
              Column(modifier = Modifier.fillMaxSize()) {
                // Window Title Bar
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF1E293B))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Text(
                    text = when (activeApp) {
                      EmulatorAppId.FILES -> if (instance.profile == VmProfileType.WINDOWS) "File Explorer — C:\\sandbox" else "Files — $currentDir"
                      EmulatorAppId.TERMINAL -> if (instance.profile == VmProfileType.WINDOWS) "Command Prompt (cmd.exe)" else "Terminal"
                      EmulatorAppId.APK_LAB -> "APK & App Sandbox Inspector"
                      EmulatorAppId.EDITOR -> if (instance.profile == VmProfileType.WINDOWS) "Notepad — $editorFilePath" else "Code Pad — $editorFilePath"
                      EmulatorAppId.BROWSER -> "Offline Web & HTML Tester"
                      EmulatorAppId.CRYPTO_CALC -> "Crypto Hasher, Hex & Calculator"
                      EmulatorAppId.NET_FIREWALL -> "Network Adapters & Firewall"
                      EmulatorAppId.SYS_MON -> if (instance.profile == VmProfileType.WINDOWS) "Task Manager" else "System Monitor"
                      EmulatorAppId.GUIDE -> "${instance.profile.shortLabel} Sandbox Guide"
                      EmulatorAppId.SETTINGS -> "Sandbox Settings & Snapshots"
                      EmulatorAppId.HOME -> ""
                    },
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                  )
                  Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                      color = Color(0xFF334155),
                      shape = RoundedCornerShape(6.dp),
                      modifier = Modifier.clickable { onSetActiveApp(EmulatorAppId.HOME) },
                    ) {
                      Text(
                        text = "_",
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                      )
                    }
                    Surface(
                      color = Color(0xFFDC2626),
                      shape = RoundedCornerShape(6.dp),
                      modifier = Modifier.clickable {
                        onSetOpenWindows(openWindows.filterNot { it == activeApp })
                        onSetActiveApp(EmulatorAppId.HOME)
                      },
                    ) {
                      Text(
                        text = "×",
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                      )
                    }
                  }
                }

                // App Window Content
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(10.dp),
                ) {
                  when (activeApp) {
                    EmulatorAppId.FILES -> EmulatorFilesApp(
                      instance = instance,
                      currentDir = currentDir,
                      entries = dirEntries,
                      textColor = windowText,
                      workspaceManager = workspaceManager,
                      onChangeDir = onSetCurrentDir,
                      onOpenInEditor = { path ->
                        scope.launch {
                          loadEditorFile(path)
                          openApp(EmulatorAppId.EDITOR)
                        }
                      },
                      onInspect = { path ->
                        scope.launch {
                          workspaceManager.inspectVirtualFile(instance.id, "/", path)
                            .onSuccess(onInspectFile)
                        }
                      },
                      onImportFile = onImportFile,
                      onRefresh = {
                        scope.launch {
                          reloadDir()
                          onFilesystemMutated()
                        }
                      },
                    )

                    EmulatorAppId.TERMINAL -> EmbeddedTerminalApp(
                      instance = instance,
                      session = session,
                      promptText = commandExecutor.formatPrompt(instance, session.cwd),
                      onRunCommand = onRunCommand,
                    )

                    EmulatorAppId.APK_LAB -> EmulatorApkLabApp(
                      instance = instance,
                      workspaceManager = workspaceManager,
                      textColor = windowText,
                      onImportFile = onImportFile,
                      onInspect = { path ->
                        scope.launch {
                          workspaceManager.inspectVirtualFile(instance.id, "/", path)
                            .onSuccess(onInspectFile)
                        }
                      },
                      onDeepProbe = { path ->
                        val cmd = when {
                          path.isBlank() -> "zip2apk"
                          path.lowercase(Locale.US).endsWith(".zip") -> "zip2apk $path"
                          else -> "apkprobe $path"
                        }
                        onRunCommand(cmd)
                        openApp(EmulatorAppId.TERMINAL)
                      },
                    )

                    EmulatorAppId.EDITOR -> EmulatorEditorApp(
                      filePath = editorFilePath,
                      content = editorContent,
                      status = editorStatus,
                      textColor = windowText,
                      onContentChange = onSetEditorContent,
                      onSave = {
                        scope.launch {
                          val f = workspaceManager.resolveSafeFile(instance.id, "/", editorFilePath)
                          if (f != null) {
                            f.parentFile?.mkdirs()
                            withContext(Dispatchers.IO) { f.writeText(editorContent, Charsets.UTF_8) }
                            onSetEditorStatus("Saved $editorFilePath")
                            onFilesystemMutated()
                          }
                        }
                      },
                      onRunScript = {
                        scope.launch {
                          val f = workspaceManager.resolveSafeFile(instance.id, "/", editorFilePath)
                          if (f != null) {
                            f.parentFile?.mkdirs()
                            withContext(Dispatchers.IO) { f.writeText(editorContent, Charsets.UTF_8) }
                            onRunCommand("run $editorFilePath")
                            openApp(EmulatorAppId.TERMINAL)
                          }
                        }
                      },
                    )

                    EmulatorAppId.BROWSER -> EmulatorWebTesterApp(
                      instance = instance,
                      offlineMode = offlineMode,
                      workspaceManager = workspaceManager,
                      textColor = windowText,
                    )

                    EmulatorAppId.CRYPTO_CALC -> EmulatorCryptoCalcApp(
                      instance = instance,
                      textColor = windowText,
                      onRunInTerminal = { cmd ->
                        onRunCommand(cmd)
                        openApp(EmulatorAppId.TERMINAL)
                      },
                    )

                    EmulatorAppId.NET_FIREWALL -> EmulatorNetFirewallApp(
                      instance = instance,
                      offlineMode = offlineMode,
                      textColor = windowText,
                      onToggleNetworkIsolation = onToggleNetworkIsolation,
                      onRunNetTest = {
                        onRunCommand("ifconfig && nettest")
                        openApp(EmulatorAppId.TERMINAL)
                      },
                    )

                    EmulatorAppId.SYS_MON -> EmulatorSystemMonitorApp(
                      instance = instance,
                      textColor = windowText,
                    )

                    EmulatorAppId.GUIDE -> VmGuideContentBody(
                      profile = instance.profile,
                      isBooted = true,
                      onTryCommand = { cmd ->
                        onRunCommand(cmd)
                        openApp(EmulatorAppId.TERMINAL)
                      },
                      onOpenSetupKits = onOpenSetupKits,
                      textColor = windowText,
                    )

                    EmulatorAppId.SETTINGS -> EmulatorConfigApp(
                      instance = instance,
                      snapshots = snapshots,
                      textColor = windowText,
                      onToggleNetworkIsolation = onToggleNetworkIsolation,
                      onCreateSnapshot = onCreateSnapshot,
                      onRestoreSnapshot = onRestoreSnapshot,
                      onResetFilesystem = onResetFilesystem,
                    )

                    EmulatorAppId.HOME -> Unit
                  }
                }
              }
            }
          }
        }
      }

      // Start Menu / Linux Apps Popup
      AnimatedVisibility(visible = showQuickPanel && instance.profile != VmProfileType.ANDROID) {
        Surface(
          color = Color(0xFF0F172A).copy(alpha = 0.96f),
          border = BorderStroke(1.dp, Color(0xFF334155)),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
          Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = if (instance.profile == VmProfileType.WINDOWS) "Start Menu" else "Applications",
              color = Color(0xFF93C5FD),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
            )
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              listOf(
                EmulatorAppId.FILES,
                EmulatorAppId.TERMINAL,
                EmulatorAppId.APK_LAB,
                EmulatorAppId.EDITOR,
                EmulatorAppId.CRYPTO_CALC,
                EmulatorAppId.NET_FIREWALL,
                EmulatorAppId.SYS_MON,
                EmulatorAppId.BROWSER,
                EmulatorAppId.GUIDE,
                EmulatorAppId.SETTINGS,
              ).forEach { app ->
                FilterChip(
                  selected = activeApp == app,
                  onClick = { openApp(app) },
                  label = { Text(app.label, maxLines = 1, softWrap = false) },
                )
              }
            }
          }
        }
      }

      // BOTTOM NAVIGATION / TASKBAR
      when (instance.profile) {
        VmProfileType.ANDROID -> {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .background(Color.Black.copy(alpha = 0.45f))
              .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            GuardIconButton(
              onClick = {
                when {
                  showRecents -> onSetShowRecents(false)
                  appDrawerOpen -> onSetAppDrawerOpen(false)
                  activeApp != EmulatorAppId.HOME -> onSetActiveApp(EmulatorAppId.HOME)
                }
              },
              modifier = Modifier.testTag("emu_android_back"),
            ) {
              Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Emulator Back", tint = Color.White)
            }
            GuardIconButton(
              onClick = {
                onSetShowRecents(false)
                onSetAppDrawerOpen(false)
                onSetActiveApp(EmulatorAppId.HOME)
              },
              modifier = Modifier.testTag("emu_android_home"),
            ) {
              Icon(Icons.Filled.Home, contentDescription = "Emulator Home", tint = Color.White)
            }
            GuardIconButton(
              onClick = { onSetShowRecents(!showRecents) },
              modifier = Modifier.testTag("emu_android_recents"),
            ) {
              Icon(Icons.Filled.ViewAgenda, contentDescription = "Emulator Recents", tint = Color.White)
            }
          }
        }

        VmProfileType.LINUX, VmProfileType.SCRATCH, VmProfileType.WINDOWS -> {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .background(Color(0xFF0A0F18).copy(alpha = 0.92f))
              .horizontalScroll(rememberScrollState())
              .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            if (instance.profile == VmProfileType.WINDOWS) {
              Surface(
                color = Color(0xFF2563EB),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                  .clickable { onSetShowQuickPanel(!showQuickPanel) }
                  .testTag("emu_win_start"),
              ) {
                Text(
                  text = "Start",
                  color = Color.White,
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
              }
            }
            Surface(
              color = if (activeApp == EmulatorAppId.HOME) Color(0xFF334155) else Color(0xFF1E293B),
              shape = RoundedCornerShape(6.dp),
              modifier = Modifier.clickable { onSetActiveApp(EmulatorAppId.HOME) },
            ) {
              Text(
                text = "Desktop",
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
              )
            }
            openWindows.forEach { win ->
              Surface(
                color = if (activeApp == win) Color(0xFF1D4ED8) else Color(0xFF1E293B),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.clickable { openApp(win) },
              ) {
                Text(
                  text = win.label,
                  color = Color.White,
                  style = MaterialTheme.typography.labelSmall,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
              }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AndroidHomeLauncher(
  instance: VmInstance,
  textOnWallpaper: Color,
  appDrawerOpen: Boolean,
  isFullScreen: Boolean,
  onToggleDrawer: () -> Unit,
  onOpenApp: (EmulatorAppId) -> Unit,
) {
  Column(
    modifier = if (isFullScreen) {
      Modifier.fillMaxSize()
    } else {
      Modifier
        .fillMaxWidth()
        .heightIn(min = 370.dp)
    },
    verticalArrangement = Arrangement.SpaceBetween,
  ) {
    // Widget + Search bar
    Column(
      modifier = Modifier
        .weight(1f, fill = false)
        .verticalScroll(rememberScrollState()),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Surface(
        color = Color.Black.copy(alpha = 0.28f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = "${instance.name} • Android ${Build.VERSION.RELEASE}",
            color = Color.White,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = "${instance.fileCount} isolated files • ${instance.snapshotCount} snapshots • ${if (instance.networkIsolated) "Network Locked" else "App Policy"}",
            color = Color(0xFFCBD5E1),
            style = MaterialTheme.typography.labelSmall,
          )
        }
      }

      Surface(
        color = Color.White.copy(alpha = 0.14f),
        shape = RoundedCornerShape(999.dp),
        modifier = Modifier
          .fillMaxWidth()
          .clickable { onOpenApp(EmulatorAppId.APK_LAB) },
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(Icons.Filled.Search, contentDescription = null, tint = textOnWallpaper, modifier = Modifier.size(18.dp))
          Text(
            text = "Inspect APKs, installed apps, or sandbox files…",
            color = textOnWallpaper.copy(alpha = 0.85f),
            style = MaterialTheme.typography.bodySmall,
          )
        }
      }

      val apps = if (appDrawerOpen) {
        listOf(
          EmulatorAppId.APK_LAB,
          EmulatorAppId.FILES,
          EmulatorAppId.TERMINAL,
          EmulatorAppId.EDITOR,
          EmulatorAppId.CRYPTO_CALC,
          EmulatorAppId.NET_FIREWALL,
          EmulatorAppId.BROWSER,
          EmulatorAppId.SYS_MON,
          EmulatorAppId.GUIDE,
          EmulatorAppId.SETTINGS,
        )
      } else {
        listOf(
          EmulatorAppId.APK_LAB,
          EmulatorAppId.FILES,
          EmulatorAppId.CRYPTO_CALC,
          EmulatorAppId.GUIDE,
        )
      }

      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        apps.forEach { app ->
          LauncherIconTile(app = app, textColor = textOnWallpaper, onClick = { onOpenApp(app) })
        }
      }
    }

    Spacer(Modifier.height(6.dp))

    // Bottom Android Hotseat Dock
    Surface(
      color = Color.Black.copy(alpha = 0.30f),
      shape = RoundedCornerShape(18.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        LauncherIconTile(EmulatorAppId.FILES, Color.White) { onOpenApp(EmulatorAppId.FILES) }
        LauncherIconTile(EmulatorAppId.TERMINAL, Color.White) { onOpenApp(EmulatorAppId.TERMINAL) }
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onToggleDrawer)
            .padding(6.dp),
        ) {
          Box(
            modifier = Modifier
              .size(44.dp)
              .clip(CircleShape)
              .background(Color.White.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(Icons.Filled.Apps, contentDescription = "All Apps", tint = Color.White)
          }
          Spacer(Modifier.height(2.dp))
          Text(if (appDrawerOpen) "Less" else "Drawer", color = Color.White, style = MaterialTheme.typography.labelSmall)
        }
        LauncherIconTile(EmulatorAppId.NET_FIREWALL, Color.White) { onOpenApp(EmulatorAppId.NET_FIREWALL) }
        LauncherIconTile(EmulatorAppId.SETTINGS, Color.White) { onOpenApp(EmulatorAppId.SETTINGS) }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DesktopIconsWorkspace(
  isWindows: Boolean,
  isFullScreen: Boolean,
  instance: VmInstance,
  onOpenApp: (EmulatorAppId) -> Unit,
) {
  Column(
    modifier = (if (isFullScreen) Modifier.fillMaxSize() else Modifier.fillMaxWidth().heightIn(min = 370.dp))
      .verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Surface(
      color = Color.Black.copy(alpha = 0.32f),
      shape = RoundedCornerShape(12.dp),
      border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Text(
        text = if (isWindows) {
          "C:\\sandbox (${instance.name}) — Tap any icon, Start, or Full-Screen to run tools"
        } else {
          "/home/user (${instance.name}) — Tap any desktop icon, Apps, or Guide to explore"
        },
        color = Color(0xFFE2E8F0),
        style = MaterialTheme.typography.labelSmall,
        modifier = Modifier.padding(10.dp),
      )
    }

    val desktopApps = listOf(
      EmulatorAppId.FILES,
      EmulatorAppId.TERMINAL,
      EmulatorAppId.EDITOR,
      EmulatorAppId.APK_LAB,
      EmulatorAppId.CRYPTO_CALC,
      EmulatorAppId.NET_FIREWALL,
      EmulatorAppId.SYS_MON,
      EmulatorAppId.BROWSER,
      EmulatorAppId.GUIDE,
      EmulatorAppId.SETTINGS,
    )
    FlowRow(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceEvenly,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      desktopApps.forEach { app ->
        LauncherIconTile(app = app, textColor = Color.White, onClick = { onOpenApp(app) })
      }
    }
  }
}

@Composable
private fun LauncherIconTile(
  app: EmulatorAppId,
  textColor: Color,
  onClick: () -> Unit,
) {
  val (icon, bg) = when (app) {
    EmulatorAppId.APK_LAB -> Icons.Filled.Android to Color(0xFF10B981)
    EmulatorAppId.FILES -> Icons.Filled.Folder to Color(0xFF3B82F6)
    EmulatorAppId.TERMINAL -> Icons.Filled.Terminal to Color(0xFF1E293B)
    EmulatorAppId.EDITOR -> Icons.Filled.EditNote to Color(0xFF8B5CF6)
    EmulatorAppId.BROWSER -> Icons.Filled.Public to Color(0xFF0EA5E9)
    EmulatorAppId.CRYPTO_CALC -> Icons.Filled.Calculate to Color(0xFFEC4899)
    EmulatorAppId.NET_FIREWALL -> Icons.Filled.Router to Color(0xFF14B8A6)
    EmulatorAppId.SYS_MON -> Icons.Filled.MonitorHeart to Color(0xFFF59E0B)
    EmulatorAppId.GUIDE -> Icons.Filled.MenuBook to Color(0xFF6366F1)
    EmulatorAppId.SETTINGS -> Icons.Filled.Settings to Color(0xFF64748B)
    EmulatorAppId.HOME -> Icons.Filled.Home to Color(0xFF334155)
  }
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = Modifier
      .width(68.dp)
      .clip(RoundedCornerShape(12.dp))
      .clickable(onClick = onClick)
      .padding(4.dp)
      .testTag("emu_icon_${app.name.lowercase(Locale.US)}"),
  ) {
    Box(
      modifier = Modifier
        .size(44.dp)
        .clip(RoundedCornerShape(12.dp))
        .background(bg)
        .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(12.dp)),
      contentAlignment = Alignment.Center,
    ) {
      Icon(icon, contentDescription = app.label, tint = Color.White, modifier = Modifier.size(22.dp))
    }
    Spacer(Modifier.height(4.dp))
    Text(
      text = app.label,
      color = textColor,
      style = MaterialTheme.typography.labelSmall,
      textAlign = TextAlign.Center,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun RecentsSwitcherPane(
  openWindows: List<EmulatorAppId>,
  onSelect: (EmulatorAppId) -> Unit,
  onCloseWindow: (EmulatorAppId) -> Unit,
  onDismiss: () -> Unit,
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 370.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text("Recent Sandbox Apps", color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
      TextButton(onClick = onDismiss) { Text("Close") }
    }
    if (openWindows.isEmpty()) {
      Text("No open sandbox apps. Tap Home to launch one.", color = Color(0xFFCBD5E1), style = MaterialTheme.typography.bodySmall)
    } else {
      openWindows.forEach { w ->
        Surface(
          color = Color(0xFF1E293B),
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, Color(0xFF475569)),
          modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelect(w) },
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(w.label, color = Color.White, style = MaterialTheme.typography.titleSmall)
            GuardIconButton(onClick = { onCloseWindow(w) }) {
              Icon(Icons.Filled.Close, contentDescription = "Close ${w.label}", tint = Color(0xFFF87171))
            }
          }
        }
      }
    }
  }
}

@Composable
private fun EmulatorFilesApp(
  instance: VmInstance,
  currentDir: String,
  entries: List<VmFsEntry>,
  textColor: Color,
  workspaceManager: VmWorkspaceManager,
  onChangeDir: (String) -> Unit,
  onOpenInEditor: (String) -> Unit,
  onInspect: (String) -> Unit,
  onImportFile: () -> Unit,
  onRefresh: () -> Unit,
) {
  val scope = rememberCoroutineScope()
  var newName by remember { mutableStateOf("") }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (currentDir != "/") {
        GuardOutlinedButton(
          onClick = {
            onChangeDir(currentDir.trimEnd('/').substringBeforeLast('/').ifEmpty { "/" })
          },
        ) {
          ButtonLabel("Up")
        }
      }
      GuardOutlinedButton(onClick = onImportFile) {
        Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        ButtonLabel("Import APK/File")
      }
      GuardOutlinedButton(onClick = onRefresh) {
        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        ButtonLabel("Refresh")
      }
    }

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      OutlinedTextField(
        value = newName,
        onValueChange = { newName = it },
        singleLine = true,
        label = { Text("New folder or file.txt") },
        modifier = Modifier.weight(1f),
      )
      GuardIconButton(
        onClick = {
          val clean = newName.trim()
          if (clean.isNotEmpty()) {
            scope.launch {
              val f = workspaceManager.resolveSafeFile(instance.id, currentDir, clean)
              if (f != null) {
                if (clean.contains('.')) {
                  f.parentFile?.mkdirs()
                  if (!f.exists()) f.writeText("", Charsets.UTF_8)
                } else {
                  f.mkdirs()
                }
                newName = ""
                onRefresh()
              }
            }
          }
        },
      ) {
        Icon(Icons.Filled.CreateNewFolder, contentDescription = "Create item", tint = MaterialTheme.colorScheme.primary)
      }
    }

    if (entries.isEmpty()) {
      Text("Directory is empty.", color = textColor.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall)
    } else {
      entries.forEach { entry ->
        Surface(
          color = Color(0xFF1E293B).copy(alpha = 0.65f),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier
            .fillMaxWidth()
            .clickable {
              if (entry.isDirectory) {
                onChangeDir(entry.virtualPath)
              } else if (entry.name.endsWith(".txt") || entry.name.endsWith(".sh") || entry.name.endsWith(".json") || entry.name.endsWith(".conf")) {
                onOpenInEditor(entry.virtualPath)
              } else {
                onInspect(entry.virtualPath)
              }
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
              tint = if (entry.isDirectory) Color(0xFF60A5FA) else Color(0xFFCBD5E1),
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = entry.name,
              color = Color.White,
              style = MaterialTheme.typography.bodySmall,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
            GuardIconButton(
              onClick = {
                scope.launch {
                  workspaceManager.resolveSafeFile(instance.id, "/", entry.virtualPath)?.deleteRecursively()
                  onRefresh()
                }
              },
            ) {
              Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete ${entry.name}", tint = Color(0xFFF87171), modifier = Modifier.size(18.dp))
            }
          }
        }
      }
    }
  }
}

@Composable
private fun EmbeddedTerminalApp(
  instance: VmInstance,
  session: VmSessionState,
  promptText: String,
  onRunCommand: (String) -> Unit,
) {
  var cmd by remember(instance.id) { mutableStateOf("") }
  val scroll = rememberLazyListState()
  LaunchedEffect(session.lines.size) {
    if (session.lines.isNotEmpty()) scroll.animateScrollToItem(session.lines.lastIndex)
  }

  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      val chips = if (instance.profile == VmProfileType.WINDOWS) {
        listOf("help", "zip2apk", "dir", "systeminfo", "dryrun", "cls")
      } else {
        listOf("help", "zip2apk", "ls -la", "free -h", "dryrun", "clear")
      }
      chips.forEach { qc ->
        Surface(
          color = Color(0xFF1E293B),
          shape = RoundedCornerShape(8.dp),
          modifier = Modifier.clickable { onRunCommand(qc) },
        ) {
          Text(
            text = qc,
            color = Color(0xFF93C5FD),
            fontFamily = FontFamily.Monospace,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
          )
        }
      }
    }

    LazyColumn(
      state = scroll,
      modifier = Modifier
        .fillMaxWidth()
        .weight(1f)
        .clip(RoundedCornerShape(8.dp))
        .background(Color(0xFF090D14))
        .padding(8.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      items(session.lines, key = { it.id }) { ln ->
        val c = when (ln.kind) {
          TerminalLineKind.PROMPT -> Color(0xFF60A5FA)
          TerminalLineKind.SUCCESS -> Color(0xFF34D399)
          TerminalLineKind.WARN -> Color(0xFFFBBF24)
          TerminalLineKind.ERROR -> Color(0xFFF87171)
          TerminalLineKind.INFO -> Color(0xFF94A3B8)
          TerminalLineKind.OUTPUT -> Color(0xFFE2E8F0)
        }
        Text(
          text = ln.text.ifEmpty { " " },
          fontFamily = FontFamily.Monospace,
          fontSize = 11.sp,
          lineHeight = 15.sp,
          color = c,
        )
      }
    }

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      OutlinedTextField(
        value = cmd,
        onValueChange = { cmd = it },
        singleLine = true,
        label = { Text(promptText, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
        keyboardActions = KeyboardActions(
          onSend = {
            if (cmd.isNotBlank()) {
              onRunCommand(cmd.trim())
              cmd = ""
            }
          },
        ),
        modifier = Modifier.weight(1f),
      )
      GuardIconButton(
        onClick = {
          if (cmd.isNotBlank()) {
            onRunCommand(cmd.trim())
            cmd = ""
          }
        },
      ) {
        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send command", tint = MaterialTheme.colorScheme.primary)
      }
    }
  }
}

@Composable
private fun EmulatorApkLabApp(
  instance: VmInstance,
  workspaceManager: VmWorkspaceManager,
  textColor: Color,
  onImportFile: () -> Unit,
  onInspect: (String) -> Unit,
  onDeepProbe: (String) -> Unit,
) {
  val context = LocalContext.current
  var sandboxApks by remember { mutableStateOf<List<VmFsEntry>>(emptyList()) }
  var hostApps by remember { mutableStateOf<List<HostAppEntry>>(emptyList()) }
  var query by remember { mutableStateOf("") }

  LaunchedEffect(instance.id, instance.fileCount) {
    sandboxApks = workspaceManager.listDirectory(instance.id, "/apps")
    hostApps = withContext(Dispatchers.IO) {
      val pm = context.packageManager
      val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
      val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
      } else {
        @Suppress("DEPRECATION")
        pm.queryIntentActivities(intent, 0)
      }
      resolved.mapNotNull { ri ->
        val pkg = ri.activityInfo?.packageName ?: return@mapNotNull null
        val lbl = ri.loadLabel(pm)?.toString() ?: pkg
        val ver = runCatching {
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0)).versionName
          } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(pkg, 0).versionName
          }
        }.getOrNull() ?: "?"
        HostAppEntry(lbl, pkg, ver)
      }.distinctBy { it.packageName }.sortedBy { it.label.lowercase(Locale.US) }.take(25)
    }
  }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    GuardButton(onClick = onImportFile, modifier = Modifier.fillMaxWidth()) {
      Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
      Spacer(Modifier.width(6.dp))
      ButtonLabel("Import APK / ZIP into /apps")
    }

    val latestZip = sandboxApks.firstOrNull { it.name.lowercase(Locale.US).endsWith(".zip") }
    GuardOutlinedButton(
      onClick = { onDeepProbe(latestZip?.virtualPath ?: "") },
      modifier = Modifier
        .fillMaxWidth()
        .testTag("emu_apk_lab_one_tap_zip2apk"),
    ) {
      Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
      Spacer(Modifier.width(6.dp))
      ButtonLabel(if (latestZip != null) "1-Tap Build: ${latestZip.name}" else "1-Tap zip2apk Scan")
    }

    Text(
      text = "Imported Sandbox APKs (${sandboxApks.size})",
      color = textColor,
      style = MaterialTheme.typography.labelLarge,
      fontWeight = FontWeight.Bold,
    )
    if (sandboxApks.isEmpty()) {
      Text(
        text = "No APKs imported yet. Import any .apk to inspect its SHA-256, manifest, .dex, and native .so libs safely without installing.",
        color = textColor.copy(alpha = 0.72f),
        style = MaterialTheme.typography.bodySmall,
      )
    } else {
      sandboxApks.forEach { apk ->
        Surface(
          color = Color(0xFF1E293B),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier
            .fillMaxWidth()
            .clickable { onInspect(apk.virtualPath) },
        ) {
          Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(apk.name, color = Color.White, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            val isZip = apk.name.lowercase(Locale.US).endsWith(".zip")
            TextButton(onClick = { onDeepProbe(apk.virtualPath) }) {
              Text(if (isZip) "zip2apk" else "DEX/ABI Probe", color = Color(0xFF60A5FA), style = MaterialTheme.typography.labelSmall)
            }
            Text("Inspect", color = Color(0xFF34D399), style = MaterialTheme.typography.labelSmall)
          }
        }
      }
    }

    OutlinedTextField(
      value = query,
      onValueChange = { query = it },
      label = { Text("Filter Installed Apps (${hostApps.size})") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )

    hostApps.filter {
      query.isBlank() || it.label.contains(query, true) || it.packageName.contains(query, true)
    }.take(8).forEach { app ->
      Surface(
        color = Color(0xFF1E293B).copy(alpha = 0.65f),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(app.label, color = Color.White, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${app.packageName} • v${app.versionName}", color = Color(0xFF94A3B8), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
          GuardOutlinedButton(
            onClick = {
              context.packageManager.getLaunchIntentForPackage(app.packageName)?.let { intent ->
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(intent) }
              }
            },
          ) {
            ButtonLabel("Launch")
          }
        }
      }
    }
  }
}

@Composable
private fun EmulatorEditorApp(
  filePath: String,
  content: String,
  status: String?,
  textColor: Color,
  onContentChange: (String) -> Unit,
  onSave: () -> Unit,
  onRunScript: () -> Unit,
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text("Editing: $filePath", color = textColor.copy(alpha = 0.8f), style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
    OutlinedTextField(
      value = content,
      onValueChange = onContentChange,
      minLines = 6,
      maxLines = 10,
      textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
      modifier = Modifier.fillMaxWidth(),
    )
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      GuardOutlinedButton(onClick = onSave, modifier = Modifier.weight(1f)) {
        Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        ButtonLabel("Save")
      }
      GuardButton(onClick = onRunScript, modifier = Modifier.weight(1f)) {
        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        ButtonLabel("Run Script")
      }
    }
    if (!status.isNullOrBlank()) {
      Text(status, color = Color(0xFF34D399), style = MaterialTheme.typography.labelSmall)
    }
  }
}

@Composable
private fun EmulatorWebTesterApp(
  instance: VmInstance,
  offlineMode: Boolean,
  workspaceManager: VmWorkspaceManager,
  textColor: Color,
) {
  var url by remember { mutableStateOf("/home/user/README.txt") }
  var output by remember { mutableStateOf("Enter a local sandbox file path (e.g. /home/user/README.txt) or URL to test network firewall isolation.") }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      OutlinedTextField(
        value = url,
        onValueChange = { url = it },
        label = { Text("Sandbox File or URL") },
        singleLine = true,
        modifier = Modifier.weight(1f),
      )
      GuardButton(
        onClick = {
          val u = url.trim()
          output = when {
            u.startsWith("http://", true) || u.startsWith("https://", true) -> when {
              offlineMode -> "BLOCKED: Global Offline Mode is ON — outbound HTTP request denied."
              instance.networkIsolated -> "BLOCKED: VM Network Lock is ON — sandboxed guest cannot reach $u."
              else -> "Policy check passed, and no external page is fetched inside this safe local previewer."
            }
            else -> {
              val f = workspaceManager.resolveSafeFile(instance.id, "/", u)
              if (f != null && f.exists() && f.isFile) {
                runCatching { f.readText(Charsets.UTF_8).take(1500) }.getOrDefault("Unable to read file.")
              } else {
                "File not found inside sandbox: $u"
              }
            }
          }
        },
      ) {
        ButtonLabel("Load")
      }
    }
    Surface(
      color = Color(0xFF090D14),
      shape = RoundedCornerShape(10.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Text(
        text = output,
        color = Color(0xFFE2E8F0),
        fontFamily = FontFamily.Monospace,
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.padding(10.dp),
      )
    }
  }
}

@Composable
private fun EmulatorSystemMonitorApp(
  instance: VmInstance,
  textColor: Color,
) {
  val context = LocalContext.current
  val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
  val mi = ActivityManager.MemoryInfo()
  am?.getMemoryInfo(mi)
  val totalRam = (mi.totalMem / (1024L * 1024L)).coerceAtLeast(1L)
  val freeRam = (mi.availMem / (1024L * 1024L)).coerceAtLeast(0L)
  val usedRam = (totalRam - freeRam).coerceAtLeast(0L)
  val ramFrac = (usedRam.toFloat() / totalRam.toFloat()).coerceIn(0f, 1f)

  val stat = runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull()
  val freeGb = stat?.let { (it.availableBlocksLong * it.blockSizeLong) / (1024f * 1024f * 1024f) } ?: 0f

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Text("Live Telemetry — ${instance.name}", color = textColor, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    Text("RAM Usage: $usedRam MB / $totalRam MB", color = textColor, style = MaterialTheme.typography.bodySmall)
    LinearProgressIndicator(progress = { ramFrac }, modifier = Modifier.fillMaxWidth())
    Text("CPU Cores: ${Runtime.getRuntime().availableProcessors()}  •  ABI: ${Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"}", color = textColor, style = MaterialTheme.typography.bodySmall)
    Text(String.format(Locale.US, "Host Free Storage: %.2f GB", freeGb), color = textColor, style = MaterialTheme.typography.bodySmall)
    Text("Sandbox Used: ${instance.diskUsedBytes / 1024} KB (${instance.fileCount} files)", color = textColor, style = MaterialTheme.typography.bodySmall)
  }
}

@Composable
private fun EmulatorConfigApp(
  instance: VmInstance,
  snapshots: List<VmSnapshotInfo>,
  textColor: Color,
  onToggleNetworkIsolation: () -> Unit,
  onCreateSnapshot: () -> Unit,
  onRestoreSnapshot: (VmSnapshotInfo) -> Unit,
  onResetFilesystem: () -> Unit,
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text("Network Isolation", color = textColor, style = MaterialTheme.typography.titleSmall)
        Text("Block simulated web/ping requests", color = textColor.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall)
      }
      Switch(checked = instance.networkIsolated, onCheckedChange = { onToggleNetworkIsolation() })
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      GuardButton(onClick = onCreateSnapshot, modifier = Modifier.weight(1f)) {
        Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        ButtonLabel("Snapshot")
      }
      GuardOutlinedButton(onClick = onResetFilesystem, modifier = Modifier.weight(1f)) {
        ButtonLabel("Reset FS")
      }
    }
    snapshots.take(4).forEach { snap ->
      Surface(color = Color(0xFF1E293B), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
        Row(
          modifier = Modifier.padding(10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(snap.label, color = Color.White, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
          GuardOutlinedButton(onClick = { onRestoreSnapshot(snap) }) { ButtonLabel("Restore") }
        }
      }
    }
  }
}

@Composable
private fun EmulatorCryptoCalcApp(
  instance: VmInstance,
  textColor: Color,
  onRunInTerminal: (String) -> Unit,
) {
  var input by remember { mutableStateOf("DeviceGuardVMAI") }
  var mathExpr by remember { mutableStateOf("(1024 * 8) + sqrt(256)") }
  var output by remember { mutableStateOf("Enter text to encode/hash or evaluate math in Terminal.") }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text("Crypto, Encoding & Scientific Math", color = textColor, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    OutlinedTextField(
      value = input,
      onValueChange = { input = it },
      label = { Text("Text or Base64 Input") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      GuardOutlinedButton(
        onClick = {
          val encoded = Base64.encodeToString(input.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
          output = "Base64 Encoded:\n$encoded"
        },
      ) { ButtonLabel("Encode B64") }
      GuardOutlinedButton(
        onClick = {
          output = runCatching {
            val bytes = Base64.decode(input.trim(), Base64.DEFAULT)
            "Decoded (${bytes.size} bytes):\n${String(bytes, Charsets.UTF_8)}"
          }.getOrElse { "Invalid Base64 string" }
        },
      ) { ButtonLabel("Decode B64") }
      GuardOutlinedButton(
        onClick = {
          val sha256 = MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
          val md5 = MessageDigest.getInstance("MD5")
            .digest(input.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
          output = "SHA-256:\n$sha256\n\nMD5:\n$md5"
        },
      ) { ButtonLabel("SHA-256 / MD5") }
    }
    OutlinedTextField(
      value = mathExpr,
      onValueChange = { mathExpr = it },
      label = { Text("Scientific Expression (sin, cos, sqrt, ^, pi)") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      GuardButton(
        onClick = { onRunInTerminal("calc $mathExpr") },
        modifier = Modifier.weight(1f),
      ) { ButtonLabel("Run calc in Terminal") }
      GuardOutlinedButton(
        onClick = { onRunInTerminal("hexdump /etc/sandbox.conf 96") },
        modifier = Modifier.weight(1f),
      ) { ButtonLabel("Hexdump Config") }
    }
    Surface(
      color = Color(0xFF090D14),
      shape = RoundedCornerShape(10.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Text(
        text = output,
        color = Color(0xFF34D399),
        fontFamily = FontFamily.Monospace,
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.padding(10.dp),
      )
    }
    Text("VM: ${instance.name} • Runs strictly offline in memory", color = textColor.copy(alpha = 0.65f), style = MaterialTheme.typography.labelSmall)
  }
}

@Composable
private fun EmulatorNetFirewallApp(
  instance: VmInstance,
  offlineMode: Boolean,
  textColor: Color,
  onToggleNetworkIsolation: () -> Unit,
  onRunNetTest: () -> Unit,
) {
  var adapters by remember { mutableStateOf<List<String>>(emptyList()) }
  LaunchedEffect(Unit) {
    adapters = withContext(Dispatchers.IO) {
      runCatching {
        NetworkInterface.getNetworkInterfaces()?.toList().orEmpty().map { nif ->
          val state = if (nif.isUp) "UP" else "DOWN"
          val addrs = nif.inetAddresses.toList()
            .filter { !it.isLinkLocalAddress }
            .joinToString(", ") { it.hostAddress ?: "" }
            .ifEmpty { "no-ip" }
          "${nif.name} [$state] • $addrs"
        }.take(10)
      }.getOrDefault(listOf("Unable to enumerate interfaces"))
    }
  }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text("VM Sandbox Network Lock", color = textColor, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(
          text = when {
            offlineMode -> "Global Offline Mode is ON (blocks all app networking)"
            instance.networkIsolated -> "Isolated — simulated outbound requests blocked"
            else -> "Open — governed by global app policy"
          },
          color = textColor.copy(alpha = 0.72f),
          style = MaterialTheme.typography.bodySmall,
        )
      }
      Switch(checked = instance.networkIsolated, onCheckedChange = { onToggleNetworkIsolation() })
    }

    GuardButton(onClick = onRunNetTest, modifier = Modifier.fillMaxWidth()) {
      ButtonLabel("Run Live ifconfig & nettest in Terminal")
    }

    Text("Host Read-Only Network Adapters", color = textColor, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    Surface(
      color = Color(0xFF090D14),
      shape = RoundedCornerShape(10.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (adapters.isEmpty()) {
          Text("Scanning interfaces…", color = Color(0xFF94A3B8), style = MaterialTheme.typography.bodySmall)
        } else {
          adapters.forEach { row ->
            Text(row, color = Color(0xFF93C5FD), fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall)
          }
        }
      }
    }
  }
}

