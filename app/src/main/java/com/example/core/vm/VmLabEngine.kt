package com.example.core.vm

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class VmPlatformCategory(val label: String) {
  ALL("All"),
  ANDROID("Android"),
  LINUX("Linux"),
  MORE("Windows / More"),
  SANDBOX("App Sandbox"),
}

enum class VmCompatRating(val label: String) {
  READY("Great Match"),
  SUPPORTED("Supported"),
  LIMITED("Heavy / Slow"),
  UNSUPPORTED("Requires More"),
}

data class VmHelperStatus(
  val packageName: String,
  val isInstalled: Boolean,
  val versionName: String?,
  val isLaunchable: Boolean,
)

data class VmHardwareProbe(
  val primaryAbi: String,
  val isArm64: Boolean,
  val cpuCores: Int,
  val totalRamMb: Long,
  val freeRamMb: Long,
  val freeStorageGb: Float,
  val androidSdk: Int,
  val androidRelease: String,
  val hasAvfFeature: Boolean,
  val hasKvmDevice: Boolean,
  val hasVsockDevice: Boolean,
  val hasWorkProfileSupport: Boolean,
  val helpers: Map<String, VmHelperStatus>,
)

data class VmCatalogItem(
  val id: String,
  val category: VmPlatformCategory,
  val title: String,
  val subtitle: String,
  val packageName: String?,
  val rootNeeded: Boolean,
  val minRamGb: Int,
  val minStorageGb: Float,
  val description: String,
  val setupSteps: List<String>,
  val copyCommandLabel: String? = null,
  val copyCommand: String? = null,
  val officialUrl: String? = null,
  val officialLinkLabel: String = "Official Guide",
  val requiresArm64: Boolean = false,
  val requiresAvfOrSdk35: Boolean = false,
  val requiresWorkProfile: Boolean = false,
)

data class SandboxDryRunResult(
  val timestampMillis: Long,
  val cacheFileCount: Int,
  val cacheBytes: Long,
  val staleTempCount: Int,
  val staleTempBytes: Long,
  val sandboxDirBytes: Long,
  val sha256CheckPassed: Boolean,
  val testHashPrefix: String,
)

class VmLabEngine(private val context: Context) {

  private val sandboxDir: File
    get() = File(context.filesDir, "vm_sandbox").apply { mkdirs() }

  suspend fun collectHardwareProbe(): VmHardwareProbe = withContext(Dispatchers.IO) {
    val abis = Build.SUPPORTED_ABIS.orEmpty()
    val primaryAbi = abis.firstOrNull().orEmpty().ifBlank { "unknown" }
    val isArm64 = abis.any { it.equals("arm64-v8a", ignoreCase = true) }

    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val memInfo = ActivityManager.MemoryInfo()
    am?.getMemoryInfo(memInfo)
    val totalRamMb = (memInfo.totalMem / (1024L * 1024L)).coerceAtLeast(0L)
    val freeRamMb = (memInfo.availMem / (1024L * 1024L)).coerceAtLeast(0L)

    val stat = runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull()
    val freeStorageGb = if (stat != null) {
      (stat.availableBlocksLong * stat.blockSizeLong) / (1024f * 1024f * 1024f)
    } else 0f

    val pm = context.packageManager
    val hasAvf = runCatching {
      pm.hasSystemFeature("android.software.virtualization_framework")
    }.getOrDefault(false)
    val hasWorkProfile = runCatching {
      pm.hasSystemFeature(PackageManager.FEATURE_MANAGED_USERS)
    }.getOrDefault(false)

    val hasKvm = runCatching { File("/dev/kvm").exists() }.getOrDefault(false)
    val hasVsock = runCatching { File("/dev/vhost-vsock").exists() }.getOrDefault(false)

    val helperPackages = listOf(
      "net.typeblog.shelter",
      "org.calyxos.bellis",
      "com.virtualmaster.android",
      "com.vmos.pro",
      "io.twoyi",
      "com.termux",
      "tech.ula",
      "com.winlator",
      "com.limbo.emu.main",
    )

    val helpers = helperPackages.associateWith { pkg ->
      val info = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
        } else {
          @Suppress("DEPRECATION")
          pm.getPackageInfo(pkg, 0)
        }
      }.getOrNull()
      val launchable = info != null && runCatching { pm.getLaunchIntentForPackage(pkg) != null }.getOrDefault(false)
      VmHelperStatus(
        packageName = pkg,
        isInstalled = info != null,
        versionName = info?.versionName,
        isLaunchable = launchable,
      )
    }

    VmHardwareProbe(
      primaryAbi = primaryAbi,
      isArm64 = isArm64,
      cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1),
      totalRamMb = totalRamMb,
      freeRamMb = freeRamMb,
      freeStorageGb = freeStorageGb,
      androidSdk = Build.VERSION.SDK_INT,
      androidRelease = Build.VERSION.RELEASE ?: "?",
      hasAvfFeature = hasAvf,
      hasKvmDevice = hasKvm,
      hasVsockDevice = hasVsock,
      hasWorkProfileSupport = hasWorkProfile,
      helpers = helpers,
    )
  }

  fun evaluateCompatibility(item: VmCatalogItem, probe: VmHardwareProbe): VmCompatRating {
    val totalRamGb = probe.totalRamMb / 1024.0
    if (item.requiresArm64 && !probe.isArm64) return VmCompatRating.UNSUPPORTED
    if (item.requiresWorkProfile && !probe.hasWorkProfileSupport) return VmCompatRating.UNSUPPORTED
    if (item.requiresAvfOrSdk35 && !probe.hasAvfFeature && probe.androidSdk < 35) return VmCompatRating.UNSUPPORTED
    if (probe.freeStorageGb < item.minStorageGb) return VmCompatRating.LIMITED
    if (totalRamGb < item.minRamGb) return VmCompatRating.LIMITED
    return if (item.packageName != null && probe.helpers[item.packageName]?.isInstalled == true) {
      VmCompatRating.READY
    } else if (item.requiresAvfOrSdk35 && probe.hasAvfFeature) {
      VmCompatRating.READY
    } else {
      VmCompatRating.SUPPORTED
    }
  }

  suspend fun runDryRunSandboxTest(): SandboxDryRunResult = withContext(Dispatchers.IO) {
    val (cacheCount, cacheBytes) = measureDir(context.cacheDir)
    val aiDir = File(context.filesDir, "ai_images")
    var staleCount = 0
    var staleBytes = 0L
    if (aiDir.exists()) {
      val cutoff = System.currentTimeMillis() - 60L * 60L * 1000L
      aiDir.listFiles()?.forEach { f ->
        if (f.isFile && f.name.startsWith("attach_") && f.lastModified() < cutoff) {
          staleCount++
          staleBytes += f.length()
        }
      }
    }

    // Real isolated write/hash/verify check inside filesDir/vm_sandbox/ (never touches real app DB/settings)
    val probeFile = File(sandboxDir, "sandbox_probe.txt")
    val payload = "fto_sandbox_${System.currentTimeMillis()}_abi=${Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"}"
    probeFile.writeText(payload, Charsets.UTF_8)
    val expected = sha256Hex(payload.toByteArray(Charsets.UTF_8))
    val actual = sha256Hex(probeFile.readBytes())
    val (_, sbBytes) = measureDir(sandboxDir)

    SandboxDryRunResult(
      timestampMillis = System.currentTimeMillis(),
      cacheFileCount = cacheCount,
      cacheBytes = cacheBytes,
      staleTempCount = staleCount,
      staleTempBytes = staleBytes,
      sandboxDirBytes = sbBytes,
      sha256CheckPassed = expected == actual,
      testHashPrefix = actual.take(16),
    )
  }

  suspend fun readSandboxNotes(): String = withContext(Dispatchers.IO) {
    val file = File(sandboxDir, "sandbox_notes.txt")
    if (file.exists()) runCatching { file.readText(Charsets.UTF_8) }.getOrDefault("") else ""
  }

  suspend fun saveSandboxNotes(text: String) = withContext(Dispatchers.IO) {
    val file = File(sandboxDir, "sandbox_notes.txt")
    file.writeText(text.take(4000), Charsets.UTF_8)
  }

  suspend fun resetSandboxWorkspace(): Long = withContext(Dispatchers.IO) {
    var removed = 0L
    sandboxDir.listFiles()?.forEach { f ->
      val len = f.length()
      if (runCatching { f.deleteRecursively() }.getOrDefault(false)) {
        removed += len
      }
    }
    removed
  }

  private fun measureDir(dir: File): Pair<Int, Long> {
    if (!dir.exists()) return 0 to 0L
    var count = 0
    var bytes = 0L
    dir.listFiles()?.forEach { child ->
      if (child.isDirectory) {
        val (c, b) = measureDir(child)
        count += c
        bytes += b
      } else {
        count++
        bytes += child.length()
      }
    }
    return count to bytes
  }

  private fun sha256Hex(bytes: ByteArray): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
    return digest.joinToString("") { "%02x".format(it) }
  }

  companion object {
    val catalog: List<VmCatalogItem> = listOf(
      // ANDROID
      VmCatalogItem(
        id = "android_shelter",
        category = VmPlatformCategory.ANDROID,
        title = "Android Work Profile (Shelter)",
        subtitle = "Native isolated Android space • Zero emulation lag",
        packageName = "net.typeblog.shelter",
        rootNeeded = false,
        minRamGb = 2,
        minStorageGb = 1.0f,
        description = "Uses Android's built-in Managed Work Profile to clone or test apps in an isolated container separated from your personal files, contacts, and storage. Best everyday sandbox on real phones.",
        setupSteps = listOf(
          "Install Shelter (open-source) from F-Droid.",
          "Open Shelter and follow the prompt to create an Android Work Profile.",
          "Install test APKs inside the Work tab (badge icon) instead of your main profile.",
          "Freeze or remove the Work Profile anytime for a clean reset.",
        ),
        officialUrl = "https://f-droid.org/packages/net.typeblog.shelter/",
        officialLinkLabel = "F-Droid Page",
        requiresWorkProfile = true,
      ),
      VmCatalogItem(
        id = "android_virtual_master",
        category = VmPlatformCategory.ANDROID,
        title = "Virtual Master / VMOS (Guest Android)",
        subtitle = "Full second Android OS inside a window • Non-root",
        packageName = "com.virtualmaster.android",
        rootNeeded = false,
        minRamGb = 4,
        minStorageGb = 6.0f,
        description = "Boots a separate virtualized Android OS image inside an app so you can test settings, APKs, or root experiments without modifying your real device. Expect heavy RAM and battery use.",
        setupSteps = listOf(
          "Free up at least 6 GB of storage and close background games.",
          "Install Virtual Master or VMOS from its official source.",
          "Create a guest Android ROM image inside the app and wait for first boot.",
          "Import only verified test APKs into the guest VM (scan them in Security Lab first).",
        ),
        officialUrl = "https://play.google.com/store/apps/details?id=com.virtualmaster.android",
        officialLinkLabel = "Play Store",
        requiresArm64 = true,
      ),
      VmCatalogItem(
        id = "android_twoyi",
        category = VmPlatformCategory.ANDROID,
        title = "Twoyi (Rootless Android Container)",
        subtitle = "Lightweight open-source Android container • ARM64",
        packageName = "io.twoyi",
        rootNeeded = false,
        minRamGb = 3,
        minStorageGb = 3.0f,
        description = "Open-source container that runs a lightweight Android environment on top of your host kernel without unlocking the bootloader or rooting your phone.",
        setupSteps = listOf(
          "Download the latest release from Twoyi's official GitHub.",
          "Grant required overlay/storage access only inside Twoyi.",
          "Wait for container extraction (~1 min on first launch).",
          "Install your test APK inside Twoyi to keep your main phone untouched.",
        ),
        officialUrl = "https://github.com/twoyi/twoyi/releases",
        officialLinkLabel = "GitHub Releases",
        requiresArm64 = true,
      ),
      VmCatalogItem(
        id = "android_avd_pc",
        category = VmPlatformCategory.ANDROID,
        title = "Android Studio Emulator (AVD on PC)",
        subtitle = "Safest way to test APKs before putting them on your phone",
        packageName = null,
        rootNeeded = false,
        minRamGb = 1,
        minStorageGb = 0.2f,
        description = "Run a real hardware-accelerated Android virtual device on Windows, macOS, or Linux, then install your GitHub-built DeviceGuard - APK Builder APK directly into it.",
        setupSteps = listOf(
          "Install Android Studio on your PC and open Device Manager.",
          "Create a Pixel virtual device running Android 14/15/16.",
          "Start the emulator and drag-and-drop your downloaded APK onto it (or run the adb command below).",
          "Take an emulator snapshot so you can roll back in 1 second after any test.",
        ),
        copyCommandLabel = "Copy ADB Install Command",
        copyCommand = "adb install -r DeviceGuard-APK-Builder-debug.apk",
        officialUrl = "https://developer.android.com/studio/run/emulator",
        officialLinkLabel = "Android Docs",
      ),

      // LINUX
      VmCatalogItem(
        id = "linux_avf_terminal",
        category = VmPlatformCategory.LINUX,
        title = "Android Linux Terminal (AVF / Debian)",
        subtitle = "Hardware-accelerated Debian VM on supported Android 15/16+",
        packageName = null,
        rootNeeded = false,
        minRamGb = 6,
        minStorageGb = 5.0f,
        description = "Google's built-in Android Virtualization Framework (AVF) runs a real KVM-backed Debian Linux VM natively in Developer Options on supported devices (e.g. Pixel 7+/9 series on Android 15/16+).",
        setupSteps = listOf(
          "Open Settings → System → Developer Options.",
          "Look for 'Linux development environment' and enable it.",
          "Open the new Terminal app and let it download the Debian VM image.",
          "Use standard apt commands inside the isolated Linux VM.",
        ),
        copyCommandLabel = "Copy Debian Update Command",
        copyCommand = "sudo apt update && sudo apt upgrade -y && sudo apt install -y htop git curl",
        officialUrl = "https://source.android.com/docs/core/virtualization",
        officialLinkLabel = "AVF Docs",
        requiresAvfOrSdk35 = true,
      ),
      VmCatalogItem(
        id = "linux_termux_proot",
        category = VmPlatformCategory.LINUX,
        title = "Termux + PRoot-Distro (Ubuntu / Debian / Alpine)",
        subtitle = "Best non-root Linux environment on Android • Fast & real",
        packageName = "com.termux",
        rootNeeded = false,
        minRamGb = 2,
        minStorageGb = 2.0f,
        description = "Runs real Ubuntu, Debian, Alpine, Arch, or Fedora userlands inside Android with zero root. Ideal for Python scripts, Git, compilers, networking tests, and learning Linux safely.",
        setupSteps = listOf(
          "Install Termux from F-Droid or GitHub (avoid the outdated Play Store version).",
          "Paste the copied setup command below into Termux.",
          "Run 'proot-distro login ubuntu' to enter your isolated Linux shell.",
          "Exit anytime with 'exit' or wipe a distro with 'proot-distro reset ubuntu'.",
        ),
        copyCommandLabel = "Copy Ubuntu Setup Command",
        copyCommand = "pkg update -y && pkg install proot-distro -y && proot-distro install ubuntu && proot-distro login ubuntu",
        officialUrl = "https://github.com/termux/termux-app/releases",
        officialLinkLabel = "Termux GitHub",
      ),
      VmCatalogItem(
        id = "linux_userland",
        category = VmPlatformCategory.LINUX,
        title = "UserLAnd (GUI Linux Apps)",
        subtitle = "Pre-packaged Ubuntu, Debian, Kali & Alpine with desktop",
        packageName = "tech.ula",
        rootNeeded = false,
        minRamGb = 3,
        minStorageGb = 2.5f,
        description = "Friendly one-tap installer for common Linux distributions with SSH or VNC graphical desktop (LXDE/XFCE) so you don't have to type setup commands manually.",
        setupSteps = listOf(
          "Install UserLAnd from Google Play or GitHub.",
          "Pick a distro (Ubuntu or Alpine is fastest on mobile).",
          "Choose Terminal (SSH) for speed or Graphical (VNC) for a desktop window.",
          "Delete the session anytime inside UserLAnd to reclaim all storage.",
        ),
        officialUrl = "https://github.com/CypherpunkArmory/UserLAnd",
        officialLinkLabel = "UserLAnd GitHub",
      ),

      // WINDOWS / MORE
      VmCatalogItem(
        id = "more_winlator",
        category = VmPlatformCategory.MORE,
        title = "Winlator (Windows Apps via Wine + Box64)",
        subtitle = "Run lightweight Windows .exe tools & classic games • ARM64",
        packageName = "com.winlator",
        rootNeeded = false,
        minRamGb = 4,
        minStorageGb = 4.0f,
        description = "Creates isolated Windows containers on ARM64 Android using Wine and Box86/Box64 CPU translation. Great for lightweight portable utilities and older PC software without touching your phone OS.",
        setupSteps = listOf(
          "Download the official APK from Winlator's GitHub releases.",
          "Open Winlator and tap '+' to create an isolated container (choose screen size & Turnip/VirGL driver).",
          "Point Drive D: to a dedicated test folder in Downloads.",
          "Launch the container to test Windows utilities safely.",
        ),
        officialUrl = "https://github.com/brunodev85/winlator/releases",
        officialLinkLabel = "Winlator GitHub",
        requiresArm64 = true,
      ),
      VmCatalogItem(
        id = "more_limbo_qemu",
        category = VmPlatformCategory.MORE,
        title = "Limbo / QEMU (Custom ISOs & Other OSes)",
        subtitle = "Full CPU emulator for Alpine x86, FreeDOS, ReactOS & ISOs",
        packageName = "com.limbo.emu.main",
        rootNeeded = false,
        minRamGb = 4,
        minStorageGb = 4.0f,
        description = "Runs QEMU system emulation on Android so you can boot lightweight custom ISO or QCOW2 images (FreeDOS, Tiny Core Linux, Alpine x86). Expect slow speeds on non-KVM phones — keep RAM/CPU low.",
        setupSteps = listOf(
          "Use tiny lightweight OS images (Tiny Core ~25 MB or Alpine ~60 MB) for usable speed.",
          "Create a new VM inside Limbo/QEMU with 1–2 CPU cores and 512–1024 MB RAM.",
          "Attach your ISO image as CD-ROM and start the VM.",
          "Keep networking disabled inside the VM for maximum safety.",
        ),
        officialUrl = "https://github.com/limboemu/limbo/releases",
        officialLinkLabel = "Limbo GitHub",
      ),
    )
  }
}
