package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.vm.VmProfileType
import com.example.ui.theme.LocalIntegrityColors

data class VmGuideSpec(
  val title: String,
  val bestUsedFor: String,
  val whatsPossible: List<String>,
  val howToUseSteps: List<String>,
  val tryCommands: List<Pair<String, String>>,
  val honestLimits: String,
  val externalOsTip: String,
)

fun guideSpecForProfile(profile: VmProfileType): VmGuideSpec = when (profile) {
  VmProfileType.ANDROID -> VmGuideSpec(
    title = "Android Safe Box Guide",
    bestUsedFor = "Safe APK inspection, app launch testing, permission/DEX auditing, script practice, and isolated file experiments before touching your main system.",
    whatsPossible = listOf(
      "Import .apk, .apks, or .zip files into /apps and run SHA-256, DEX, native .so ABI, signing cert, and string extraction without installing.",
      "Use the Android GUI launcher (tap Status Bar for Quick Controls, App Drawer, Recents switcher, Back/Home bar, plus Full-Screen mode).",
      "Inspect installed host launcher apps in APK Lab, edit shell scripts in Code Pad, test firewall blocks in Net & Firewall, and save ZIP snapshots.",
      "Run ADB-style commands in Terminal: getprop, apkprobe /apps/file.apk, strings, hexdump, dryrun, zip, unzip, calc, base64.",
    ),
    howToUseSteps = listOf(
      "1. Tap Boot VM -> stay in GUI Emulator or tap the Full-Screen icon for edge-to-edge phone-style workspace.",
      "2. Open APK Lab to import any downloaded APK into /apps safely and inspect its internal libraries and hashes.",
      "3. Before testing risky edits, open VM Config or Snapshots and tap Save ZIP Snapshot so you can roll back in 1 tap.",
      "4. Tap the top Status Bar at any time to toggle Network Lock, Dark/Light guest theme, or snap a backup.",
    ),
    tryCommands = listOf(
      "Inspect host props" to "getprop && lscpu",
      "Check free RAM & disk" to "free -h && df -h",
      "Test offline firewall" to "ifconfig && nettest",
      "Run starter script" to "run check.sh",
    ),
    honestLimits = "This built-in Android sandbox provides a real isolated filesystem + GUI desktop + binary/APK audit tools inside private app storage, NOT a nested Android OS kernel hypervisor (it cannot execute alien APKs inside a separate Android kernel). For a real secondary Android user space, use Shelter (Work Profile) in Full OS Setup Kits.",
    externalOsTip = "Need real isolated app execution? Switch to 'Full OS Setup Kits' and use Shelter (Work Profile) — zero root required.",
  )

  VmProfileType.LINUX -> VmGuideSpec(
    title = "Linux Test Box Guide",
    bestUsedFor = "Learning & running Linux shell commands, chaining pipelines, editing & running automation scripts, analyzing binaries, hashing, and safe archive packaging.",
    whatsPossible = listOf(
      "Real persistent Linux directory tree (/home/user, /etc, /tmp, /apps, /storage/imports) stored strictly in isolated app sandbox storage.",
      "Command chaining (&&, ;) and pipes (| grep, | head, | tail, | wc, | sort) plus file redirection (> and >>).",
      "Developer tools: Code Pad editor with Save + Run Script, diff, sort, uniq, hexdump, strings, sha256sum, zip/unzip (Zip-Slip protected), calc, base64.",
      "Live system diagnostics via Monitor app and shell commands (ps, free -h, df -h, lscpu, ifconfig).",
    ),
    howToUseSteps = listOf(
      "1. Boot Linux Test Box and switch to Full-Screen mode for desktop-style multitasking with top Apps menu + bottom window bar.",
      "2. Open Code Pad to edit /home/user/check.sh, add commands (like ls -la | grep txt), tap Save, and tap Run Script.",
      "3. Open Terminal and try pipelines like: ls -la /etc && cat /etc/sandbox.conf | grep PROFILE",
      "4. Save ZIP snapshots anytime before deleting or modifying test folders.",
    ),
    tryCommands = listOf(
      "Tree + disk usage" to "tree / && du /home/user",
      "Write & sort notes" to "echo zebra > list.txt && echo alpha >> list.txt && sort list.txt",
      "Check crypto & math" to "calc (1024 * 8) + sqrt(256) && base64 DeviceGuardVMAI",
      "Check adapters & procs" to "ps && ifconfig",
    ),
    honestLimits = "Runs a custom pure-Kotlin isolated shell + GUI desktop without root. It executes real file/archive/binary inspection tools safely inside the sandbox, but does not ship a Linux kernel or apt/glibc compiler. For full Ubuntu/Debian/apt, use Termux + PRoot-Distro or Android Linux Terminal (AVF) in Full OS Setup Kits.",
    externalOsTip = "Need real Ubuntu/Debian apt packages? Open 'Full OS Setup Kits' for Termux + PRoot-Distro or AVF Terminal.",
  )

  VmProfileType.WINDOWS -> VmGuideSpec(
    title = "Windows Prompt Box Guide",
    bestUsedFor = "Practicing Windows Command Prompt (cmd.exe) style workflows, Notepad batch editing, Task Manager telemetry inspection, and isolated Windows-style file organization.",
    whatsPossible = listOf(
      "Windows desktop GUI with Start Menu, Taskbar, minimize/close window controls, Full-Screen desktop mode, Notepad (Code Pad), and Task Manager (Monitor).",
      "Windows-compatible shell aliases: dir, type, md, copy, move, del / rd, cls, ver, systeminfo, plus full C:\\sandbox\\ prompt pathing.",
      "Cross-compatible power tools: apkprobe, zip, unzip, hexdump, strings, sha256sum, calc, base64, diff, ifconfig.",
      "Simulated Air-Gapped / App-Policy network firewall switching for offline file auditing.",
    ),
    howToUseSteps = listOf(
      "1. Boot Windows Prompt Box and tap Start in the bottom-left taskbar to open Files, cmd.exe, Notepad, or Task Manager.",
      "2. Tap Full Screen in the top bar for a spacious desktop layout.",
      "3. Open Command Prompt and try dir, systeminfo, or create a batch note with echo Hello > note.txt && type note.txt.",
      "4. Use VM Config to lock network access or restore a previous ZIP snapshot.",
    ),
    tryCommands = listOf(
      "Windows sysinfo & dir" to "systeminfo && dir",
      "Create & read a file" to "echo WindowsSandboxTest > demo.txt && type demo.txt",
      "Task & memory check" to "ps && free",
      "Base64 & calculator" to "calc (64 * 1024) && base64 -e SandboxWin",
    ),
    honestLimits = "Android runs on ARM hardware without a Windows kernel; this environment simulates the Windows Desktop + cmd.exe workflow inside safe sandbox storage and cannot natively execute Windows .exe / DirectX binaries. For real Windows .exe programs, use Winlator or Limbo/QEMU in Full OS Setup Kits.",
    externalOsTip = "Need to run real Windows .exe apps on ARM Android? Check Winlator in 'Full OS Setup Kits'.",
  )

  VmProfileType.SCRATCH -> VmGuideSpec(
    title = "Custom Scratch Sandbox Guide",
    bestUsedFor = "Disposable throwaway experiments, untrusted archive extraction (unzip with Zip-Slip protection), binary string analysis, and quick resettable storage tests.",
    whatsPossible = listOf(
      "512 MB / 128 MB configurable quota sandbox isolated from your other Linux/Android/Windows VMs.",
      "All GUI apps (Files, Terminal, APK Lab, Code Pad, Crypto Calc, Net Firewall, Monitor, Config) + Full-Screen mode.",
      "1-tap Reset FS or Restore ZIP Snapshot whenever an experiment gets messy.",
    ),
    howToUseSteps = listOf(
      "1. Take a ZIP snapshot first so your clean state is saved.",
      "2. Import suspicious ZIPs/APKs via Files or APK Lab and audit them with apkprobe, strings, hexdump, or unzip.",
      "3. When done, delete the VM or run reset-fs to wipe everything inside it.",
    ),
    tryCommands = listOf(
      "Inspect README" to "cat /home/user/README.txt",
      "Hexdump config" to "hexdump /etc/sandbox.conf 96",
      "Dry-run device preview" to "dryrun",
    ),
    honestLimits = "Isolated app-private workspace for safe file/script/archive testing — zero host files or system settings can be modified.",
    externalOsTip = "Clone or delete scratch VMs anytime directly from the VM inventory list.",
  )
}

@Composable
fun VmProfileGuideDialog(
  profile: VmProfileType,
  isBooted: Boolean,
  onTryCommand: ((String) -> Unit)? = null,
  onOpenSetupKits: (() -> Unit)? = null,
  onDismiss: () -> Unit,
) {
  val spec = guideSpecForProfile(profile)
  val icon: ImageVector = when (profile) {
    VmProfileType.ANDROID -> Icons.Filled.Android
    VmProfileType.LINUX, VmProfileType.SCRATCH -> Icons.Filled.Terminal
    VmProfileType.WINDOWS -> Icons.Filled.DeveloperBoard
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(spec.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
      }
    },
    text = {
      VmGuideContentBody(
        profile = profile,
        isBooted = isBooted,
        onTryCommand = { cmd ->
          onDismiss()
          onTryCommand?.invoke(cmd)
        },
        onOpenSetupKits = onOpenSetupKits?.let { cb ->
          {
            onDismiss()
            cb()
          }
        },
      )
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("Got It") }
    },
  )
}

@Composable
fun VmGuideContentBody(
  profile: VmProfileType,
  isBooted: Boolean,
  onTryCommand: ((String) -> Unit)? = null,
  onOpenSetupKits: (() -> Unit)? = null,
  textColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
) {
  val spec = guideSpecForProfile(profile)
  val palette = LocalIntegrityColors.current

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Surface(
      color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
      shape = RoundedCornerShape(12.dp),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Icon(Icons.Filled.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
          Text("What It's Used For", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = textColor)
        }
        Text(spec.bestUsedFor, style = MaterialTheme.typography.bodySmall, color = textColor.copy(alpha = 0.88f))
      }
    }

    Text("What's Possible Here", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
    spec.whatsPossible.forEach { bullet ->
      Text("• $bullet", style = MaterialTheme.typography.bodySmall, color = textColor.copy(alpha = 0.88f))
    }

    Text("How to Use", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
    spec.howToUseSteps.forEach { step ->
      Text(step, style = MaterialTheme.typography.bodySmall, color = textColor.copy(alpha = 0.88f))
    }

    if (onTryCommand != null) {
      Text(
        text = if (isBooted) "Tap to Try in This VM" else "Example Commands (Boot VM to Run)",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.secondary,
      )
      spec.tryCommands.forEach { (label, cmd) ->
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
          shape = RoundedCornerShape(10.dp),
          border = BorderStroke(1.dp, palette.cardBorder),
          modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = isBooted) { onTryCommand(cmd) },
        ) {
          Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = textColor)
              Text(cmd, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary)
            }
            if (isBooted) {
              Spacer(Modifier.width(8.dp))
              Icon(Icons.Filled.PlayArrow, contentDescription = "Run $label", tint = palette.pass, modifier = Modifier.size(18.dp))
            }
          }
        }
      }
    }

    Surface(
      color = MaterialTheme.colorScheme.surfaceContainerLow,
      shape = RoundedCornerShape(12.dp),
      border = BorderStroke(1.dp, palette.cardBorder),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier.padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
      ) {
        Icon(Icons.Filled.Info, contentDescription = null, tint = palette.warn, modifier = Modifier.size(18.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text("Honest Scope & Next Step", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = textColor)
          Text(spec.honestLimits, style = MaterialTheme.typography.bodySmall, color = textColor.copy(alpha = 0.85f))
          Text(spec.externalOsTip, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
        }
      }
    }

    if (onOpenSetupKits != null) {
      Spacer(Modifier.height(2.dp))
      GuardOutlinedButton(onClick = onOpenSetupKits, modifier = Modifier.fillMaxWidth()) {
        ButtonLabel("Open Full OS Setup Kits")
      }
    }
  }
}
