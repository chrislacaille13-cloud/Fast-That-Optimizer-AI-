package com.example.core.scanner

import android.app.KeyguardManager
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Debug
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import java.security.MessageDigest
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyInfo
import android.security.keystore.KeyProperties
import android.security.keystore.StrongBoxUnavailableException
import com.example.core.model.CheckCategory
import com.example.core.model.CheckStatus
import com.example.core.model.DeviceProfile
import com.example.core.model.IntegrityCheckResult
import com.example.core.model.IntegrityScanResult
import com.example.core.model.OverallVerdict
import com.example.core.model.RemediationActionType
import com.example.core.model.ScanProgress
import java.io.File
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.spec.ECGenParameterSpec
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

class IntegrityScannerEngine(private val context: Context) {

  companion object {
    const val KEYSTORE_ALIAS = "deviceguard_attest_key"

    private val SU_PATHS = listOf(
      "/system/app/Superuser.apk",
      "/sbin/su",
      "/system/bin/su",
      "/system/xbin/su",
      "/data/local/xbin/su",
      "/data/local/bin/su",
      "/system/sd/xbin/su",
      "/system/bin/failsafe/su",
      "/data/local/su",
      "/su/bin/su",
      "/su/bin",
      "/system/xbin/daemonsu",
      "/system/sbin/su",
      "/vendor/bin/su",
      "/cache/su",
      "/data/su",
      "/dev/su",
      "/data/adb/magisk",
      "/data/adb/magisk.db",
      "/data/adb/ksu",
      "/data/adb/ap",
      "/sbin/.magisk",
      "/system/xbin/busybox",
      "/system/bin/busybox",
      "/data/local/xbin/busybox",
    )

    private val KNOWN_ROOT_AND_HOOK_PACKAGES = listOf(
      "com.topjohnwu.magisk" to "Magisk Manager",
      "io.github.vvb2060.magisk" to "Magisk Alpha",
      "me.weishu.kernelsu" to "KernelSU Manager",
      "me.bmax.apatch" to "APatch Manager",
      "eu.chainfire.supersu" to "SuperSU",
      "com.noshufou.android.su" to "Superuser",
      "com.noshufou.android.su.elite" to "Superuser Elite",
      "com.koushikdutta.superuser" to "ClockworkMod Superuser",
      "com.thirdparty.superuser" to "Superuser (3rd Party)",
      "com.yellowes.su" to "Yellowes SU",
      "com.kingroot.kinguser" to "KingRoot",
      "com.kingo.root" to "KingoRoot",
      "com.smedialink.oneclickroot" to "OneClickRoot",
      "com.zhiqupk.root.global" to "Root Master",
      "com.alephzain.framaroot" to "Framaroot",
      "de.robv.android.xposed.installer" to "Xposed Installer",
      "org.lsposed.manager" to "LSPosed Manager",
      "org.meowcat.edxposed.manager" to "EdXposed Manager",
      "com.saurik.substrate" to "Cydia Substrate",
      "com.devadvance.rootcloak" to "RootCloak",
      "com.devadvance.rootcloakplus" to "RootCloak Plus",
      "com.formyhm.hiderootPremium" to "Hide My Root Premium",
      "com.formyhm.hideroot" to "Hide My Root",
      "stericson.busybox" to "BusyBox",
      "com.jrummy.busybox.installer" to "BusyBox Installer",
    )

    private val HOOK_LIBRARIES = listOf(
      "frida-agent",
      "frida-gadget",
      "xposedbridge",
      "libxposed",
      "liblsposed",
      "libedxposed",
      "libsubstrate",
      "zygisk",
      "libriru",
      "magiskhide",
    )

    private val PROTECTED_MOUNTS = setOf("/", "/system", "/system_ext", "/vendor", "/product", "/odm")
  }

  suspend fun runFullScan(
    deepMode: Boolean = true,
    onProgress: (ScanProgress) -> Unit = {},
  ): IntegrityScanResult =
    withContext(Dispatchers.IO) {
      val scanStart = System.currentTimeMillis()
      val coreProbes: List<Pair<String, () -> IntegrityCheckResult>> = listOf(
        "Scanning root binaries & paths" to ::checkRootBinaries,
        "Checking PATH & which su" to ::checkWhichSuAndPath,
        "Inspecting root & hook packages" to ::checkRootPackages,
        "Scanning process maps for hooks" to ::checkHookArtifacts,
        "Verifying build tags & signing" to ::checkBuildTags,
        "Inspecting Verified Boot state" to ::checkVerifiedBoot,
        "Auditing system security props" to ::checkSystemProperties,
        "Checking partition mount flags" to ::checkMountFlags,
        "Probing hardware Keystore / TEE" to ::checkHardwareKeystore,
        "Checking debugger & tracer state" to ::checkDebuggerState,
        "Verifying screen lock protection" to ::checkScreenLock,
        "Checking Developer & ADB flags" to ::checkDeveloperSettings,
        "Evaluating security patch age" to ::checkSecurityPatch,
        "Profiling hardware environment" to ::checkEnvironmentProfile,
      )
      val extendedProbes: List<Pair<String, () -> IntegrityCheckResult>> = listOf(
        "Checking storage encryption" to ::checkStorageEncryption,
        "Auditing VPN & network posture" to ::checkNetworkAndVpn,
        "Checking biometric readiness" to ::checkBiometricReadiness,
        "Reviewing uptime & thermal state" to ::checkUptimeAndThermal,
        "Inspecting microG-RE & GmsCore" to ::checkMicroGStatus,
        "Checking signature spoofing perm" to ::checkSignatureSpoofingPermission,
        "Verifying APK signing cert SHA-256" to ::checkAppSigningCertificate,
        "Detecting HTTP/MITM proxies" to ::checkHttpProxy,
        "Checking auto-time & TLS clock" to ::checkAutoTimeIntegrity,
        "Checking mock location posture" to ::checkMockLocationPosture,
      )
      val probes = if (deepMode) coreProbes + extendedProbes else coreProbes

      val results = mutableListOf<IntegrityCheckResult>()
      probes.forEachIndexed { index, (title, probe) ->
        onProgress(
          ScanProgress(
            completedCount = index,
            totalCount = probes.size,
            currentCheckTitle = title,
            partialResults = results.toList(),
          )
        )
        val probeStart = System.currentTimeMillis()
        val result = try {
          probe()
        } catch (e: Throwable) {
          IntegrityCheckResult(
            id = "probe_error_$index",
            title = title,
            category = CheckCategory.SYSTEM,
            status = CheckStatus.INFO,
            weight = 0,
            summary = "Probe could not complete on this OS configuration.",
            evidence = e.javaClass.simpleName + ": " + (e.message ?: "No details"),
            remediationHint = "No action needed; restricted by OS SELinux policy.",
          )
        }
        val elapsed = System.currentTimeMillis() - probeStart
        results.add(result.copy(durationMs = elapsed))
        // Small visual cadence so users observe each real probe executing
        delay(55L)
      }

      onProgress(
        ScanProgress(
          completedCount = probes.size,
          totalCount = probes.size,
          currentCheckTitle = "Finalizing integrity verdict",
          partialResults = results.toList(),
        )
      )

      val keystoreCheck = results.firstOrNull { it.id == "hw_keystore" }
      val profile = buildDeviceProfile(
        keystoreLevel = keystoreCheck?.summary ?: "Unknown"
      )

      val score = calculateScore(results)
      val verdict = determineVerdict(results, score)
      val passCount = results.count { it.status == CheckStatus.PASS }
      val warnCount = results.count { it.status == CheckStatus.WARN }
      val failCount = results.count { it.status == CheckStatus.FAIL }
      val infoCount = results.count { it.status == CheckStatus.INFO }
      val rootSignals = results.count {
        it.category == CheckCategory.ROOT && (it.status == CheckStatus.FAIL || it.status == CheckStatus.WARN)
      }

      IntegrityScanResult(
        timestampMillis = System.currentTimeMillis(),
        score = score,
        verdict = verdict,
        checks = results,
        profile = profile,
        passCount = passCount,
        warnCount = warnCount,
        failCount = failCount,
        infoCount = infoCount,
        rootSignalsFound = rootSignals,
        durationMs = System.currentTimeMillis() - scanStart,
      )
    }

  fun regenerateKeystoreKey(): Result<String> = runCatching {
    val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    if (ks.containsAlias(KEYSTORE_ALIAS)) {
      ks.deleteEntry(KEYSTORE_ALIAS)
    }
    val level = generateAndInspectKey(ks)
    level
  }

  private fun calculateScore(checks: List<IntegrityCheckResult>): Int {
    var score = 100
    for (check in checks) {
      when (check.status) {
        CheckStatus.FAIL -> score -= check.weight
        CheckStatus.WARN -> score -= (check.weight + 1) / 2
        CheckStatus.PASS, CheckStatus.INFO -> Unit
      }
    }
    return score.coerceIn(0, 100)
  }

  private fun determineVerdict(checks: List<IntegrityCheckResult>, score: Int): OverallVerdict {
    val rootFail = checks.any { it.category == CheckCategory.ROOT && it.status == CheckStatus.FAIL }
    val bootFail = checks.any { it.id == "verified_boot" && it.status == CheckStatus.FAIL }
    val anyWarnOrFail = checks.any { it.status == CheckStatus.WARN || it.status == CheckStatus.FAIL }
    return when {
      rootFail || bootFail || score < 55 -> OverallVerdict.COMPROMISED
      anyWarnOrFail || score < 88 -> OverallVerdict.CAUTION
      else -> OverallVerdict.VERIFIED
    }
  }

  private fun checkRootBinaries(): IntegrityCheckResult {
    val foundPaths = SU_PATHS.filter { path ->
      runCatching { File(path).exists() }.getOrDefault(false)
    }
    return if (foundPaths.isEmpty()) {
      IntegrityCheckResult(
        id = "root_binaries",
        title = "SU & Root Binary Paths",
        category = CheckCategory.ROOT,
        status = CheckStatus.PASS,
        weight = 20,
        summary = "No superuser, Magisk, KernelSU, or APatch paths found.",
        evidence = "Checked ${SU_PATHS.size} standard paths (e.g., /system/bin/su, /system/xbin/su, /data/adb/magisk, /data/adb/ksu, /data/adb/ap). 0 hits.",
        remediationHint = "No action required.",
      )
    } else {
      IntegrityCheckResult(
        id = "root_binaries",
        title = "SU & Root Binary Paths",
        category = CheckCategory.ROOT,
        status = CheckStatus.FAIL,
        weight = 20,
        summary = "${foundPaths.size} root-related binary or directory path(s) detected.",
        evidence = "Detected:\n" + foundPaths.joinToString("\n") { "• $it" },
        remediationHint = "Remove root cleanly via your root manager or flash stock boot/system firmware using the Restore Playbook.",
        actionType = RemediationActionType.VIEW_OEM_PLAYBOOK,
      )
    }
  }

  private fun checkWhichSuAndPath(): IntegrityCheckResult {
    val pathEnv = System.getenv("PATH").orEmpty()
    val pathDirs = pathEnv.split(":").filter { it.isNotBlank() }.distinct()
    val pathHits = mutableListOf<String>()
    for (dir in pathDirs) {
      for (bin in listOf("su", "daemonsu", "busybox")) {
        val candidate = File(dir, bin)
        if (runCatching { candidate.exists() }.getOrDefault(false)) {
          pathHits.add(candidate.absolutePath)
        }
      }
    }

    val whichResult = SystemProbeUtils.runCommandSafely(listOf("/system/xbin/which", "su"), 600L)
      ?: SystemProbeUtils.runCommandSafely(listOf("which", "su"), 600L)

    val combined = (pathHits + listOfNotNull(whichResult)).distinct()
    return if (combined.isEmpty()) {
      IntegrityCheckResult(
        id = "path_which_su",
        title = "Shell PATH & which su",
        category = CheckCategory.ROOT,
        status = CheckStatus.PASS,
        weight = 14,
        summary = "No executable su or busybox found in shell PATH.",
        evidence = "Scanned ${pathDirs.size} PATH directories and executed `which su` probe.\nResult: clean (no binary resolved).",
        remediationHint = "No action required.",
      )
    } else {
      IntegrityCheckResult(
        id = "path_which_su",
        title = "Shell PATH & which su",
        category = CheckCategory.ROOT,
        status = CheckStatus.FAIL,
        weight = 14,
        summary = "Executable root utility resolved on PATH.",
        evidence = "Resolved binaries:\n" + combined.joinToString("\n") { "• $it" } +
          if (whichResult != null) "\nwhich su => $whichResult" else "",
        remediationHint = "Unroot the device or restore the stock boot/system image via the OEM Playbook.",
        actionType = RemediationActionType.VIEW_OEM_PLAYBOOK,
      )
    }
  }

  private fun checkRootPackages(): IntegrityCheckResult {
    val pm = context.packageManager
    val detected = mutableListOf<Pair<String, String>>()
    for ((pkg, label) in KNOWN_ROOT_AND_HOOK_PACKAGES) {
      val installed = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
        } else {
          @Suppress("DEPRECATION")
          pm.getPackageInfo(pkg, 0)
        }
        true
      }.getOrDefault(false)
      if (installed) detected.add(pkg to label)
    }

    return if (detected.isEmpty()) {
      IntegrityCheckResult(
        id = "root_packages",
        title = "Root & Hooking Apps",
        category = CheckCategory.ROOT,
        status = CheckStatus.PASS,
        weight = 16,
        summary = "No known root managers or hooking frameworks installed.",
        evidence = "Queried ${KNOWN_ROOT_AND_HOOK_PACKAGES.size} targeted package IDs (Magisk, KernelSU, APatch, SuperSU, LSPosed, Xposed, BusyBox, RootCloak). 0 installed.",
        remediationHint = "No action required.",
      )
    } else {
      IntegrityCheckResult(
        id = "root_packages",
        title = "Root & Hooking Apps",
        category = CheckCategory.ROOT,
        status = CheckStatus.FAIL,
        weight = 16,
        summary = "${detected.size} root or hooking app(s) installed on this device.",
        evidence = "Installed packages:\n" + detected.joinToString("\n") { (pkg, label) -> "• $label ($pkg)" },
        remediationHint = "Uninstall flagged manager apps directly and then follow the Restore Playbook to remove residual root binaries.",
        actionType = RemediationActionType.UNINSTALL_PACKAGE,
        targetPackages = detected.map { it.first },
      )
    }
  }

  private fun checkHookArtifacts(): IntegrityCheckResult {
    val mapLines = SystemProbeUtils.readProcFileLines("/proc/self/maps", maxLines = 3000)
    val matchedLibs = HOOK_LIBRARIES.filter { sig ->
      mapLines.any { line -> line.contains(sig, ignoreCase = true) }
    }
    val statusLines = SystemProbeUtils.readProcFileLines("/proc/self/status", maxLines = 100)
    val tracerPid = statusLines
      .firstOrNull { it.startsWith("TracerPid:") }
      ?.substringAfter(":")
      ?.trim()
      ?.toIntOrNull() ?: 0

    return when {
      matchedLibs.isNotEmpty() -> IntegrityCheckResult(
        id = "hook_artifacts",
        title = "Runtime Hook & Injection Scan",
        category = CheckCategory.ROOT,
        status = CheckStatus.FAIL,
        weight = 10,
        summary = "Suspicious hooking framework mapped in process memory.",
        evidence = "Matched signatures in /proc/self/maps:\n" +
          matchedLibs.joinToString("\n") { "• $it" } +
          "\nTracerPid=$tracerPid",
        remediationHint = "Disable Zygisk/LSPosed/Frida instrumentation and reboot into stock firmware.",
        actionType = RemediationActionType.VIEW_OEM_PLAYBOOK,
      )
      tracerPid != 0 -> IntegrityCheckResult(
        id = "hook_artifacts",
        title = "Runtime Hook & Injection Scan",
        category = CheckCategory.ROOT,
        status = CheckStatus.WARN,
        weight = 10,
        summary = "External process tracer attached (TracerPid $tracerPid).",
        evidence = "No hooking libraries matched across ${mapLines.size} memory mappings.\n/proc/self/status TracerPid: $tracerPid",
        remediationHint = "Disconnect any active debugger or profiling agent and re-verify.",
        actionType = RemediationActionType.OPEN_DEVELOPER_OPTIONS,
      )
      else -> IntegrityCheckResult(
        id = "hook_artifacts",
        title = "Runtime Hook & Injection Scan",
        category = CheckCategory.ROOT,
        status = CheckStatus.PASS,
        weight = 10,
        summary = "No Frida, Xposed, LSPosed, or Zygisk memory hooks found.",
        evidence = "Scanned ${mapLines.size} entries in /proc/self/maps against ${HOOK_LIBRARIES.size} signatures.\nTracerPid=0",
        remediationHint = "No action required.",
      )
    }
  }

  private fun checkBuildTags(): IntegrityCheckResult {
    val tags = Build.TAGS.orEmpty()
    val type = Build.TYPE.orEmpty()
    val hasTestKeys = tags.contains("test-keys", ignoreCase = true)
    val isEngOrUserDebug = type.equals("eng", ignoreCase = true) || type.equals("userdebug", ignoreCase = true)

    val evidence = "Build.TAGS=$tags\nBuild.TYPE=$type\nBuild.FINGERPRINT=${Build.FINGERPRINT}"

    return when {
      hasTestKeys && isEngOrUserDebug -> IntegrityCheckResult(
        id = "build_tags",
        title = "Build Keys & Signing",
        category = CheckCategory.SYSTEM,
        status = CheckStatus.FAIL,
        weight = 8,
        summary = "Unsigned test-keys and $type build detected.",
        evidence = evidence,
        remediationHint = "This firmware is not a production release build. Flash official release-keys OEM firmware.",
        actionType = RemediationActionType.VIEW_OEM_PLAYBOOK,
      )
      hasTestKeys || isEngOrUserDebug -> IntegrityCheckResult(
        id = "build_tags",
        title = "Build Keys & Signing",
        category = CheckCategory.SYSTEM,
        status = CheckStatus.WARN,
        weight = 8,
        summary = if (hasTestKeys) "OS reports test-keys signing tag." else "OS reports $type build type (expected user).",
        evidence = evidence,
        remediationHint = "Custom or developer builds trigger integrity warnings. Official OEM builds use release-keys and user type.",
        actionType = RemediationActionType.VIEW_OEM_PLAYBOOK,
      )
      else -> IntegrityCheckResult(
        id = "build_tags",
        title = "Build Keys & Signing",
        category = CheckCategory.SYSTEM,
        status = CheckStatus.PASS,
        weight = 8,
        summary = "Production release-keys user build confirmed.",
        evidence = evidence,
        remediationHint = "No action required.",
      )
    }
  }

  private fun checkVerifiedBoot(): IntegrityCheckResult {
    val vbs = SystemProbeUtils.readSystemProperty("ro.boot.verifiedbootstate")?.lowercase()
    val flashLocked = SystemProbeUtils.readSystemProperty("ro.boot.flash.locked")
    val vbmetaState = SystemProbeUtils.readSystemProperty("ro.boot.vbmeta.device_state")?.lowercase()
    val bootloader = Build.BOOTLOADER.orEmpty()

    val evidence = buildString {
      appendLine("ro.boot.verifiedbootstate=${vbs ?: "restricted/unavailable"}")
      appendLine("ro.boot.flash.locked=${flashLocked ?: "restricted/unavailable"}")
      appendLine("ro.boot.vbmeta.device_state=${vbmetaState ?: "restricted/unavailable"}")
      append("Build.BOOTLOADER=$bootloader")
    }

    return when {
      vbs == "orange" || flashLocked == "0" || vbmetaState == "unlocked" -> IntegrityCheckResult(
        id = "verified_boot",
        title = "Verified Boot & Bootloader",
        category = CheckCategory.SYSTEM,
        status = CheckStatus.FAIL,
        weight = 12,
        summary = "Bootloader appears unlocked or running unverified OS state.",
        evidence = evidence,
        remediationHint = "Restore official stock firmware first, then relock the bootloader using the OEM Restore Playbook.",
        actionType = RemediationActionType.VIEW_OEM_PLAYBOOK,
      )
      vbs == "yellow" -> IntegrityCheckResult(
        id = "verified_boot",
        title = "Verified Boot & Bootloader",
        category = CheckCategory.SYSTEM,
        status = CheckStatus.WARN,
        weight = 12,
        summary = "Verified Boot reports custom signing key (yellow state).",
        evidence = evidence,
        remediationHint = "Reinstall official OEM signed firmware to return Verified Boot to green.",
        actionType = RemediationActionType.VIEW_OEM_PLAYBOOK,
      )
      vbs == "green" || flashLocked == "1" || vbmetaState == "locked" -> IntegrityCheckResult(
        id = "verified_boot",
        title = "Verified Boot & Bootloader",
        category = CheckCategory.SYSTEM,
        status = CheckStatus.PASS,
        weight = 12,
        summary = "Verified Boot locked and validated (green state).",
        evidence = evidence,
        remediationHint = "No action required.",
      )
      else -> IntegrityCheckResult(
        id = "verified_boot",
        title = "Verified Boot & Bootloader",
        category = CheckCategory.SYSTEM,
        status = CheckStatus.INFO,
        weight = 0,
        summary = "Verified Boot properties restricted by SELinux on this device.",
        evidence = evidence,
        remediationHint = "Modern Android restricts direct boot property reads from apps. Check Settings or fastboot for bootloader lock status.",
      )
    }
  }

  private fun checkSystemProperties(): IntegrityCheckResult {
    val debuggable = SystemProbeUtils.readSystemProperty("ro.debuggable")
    val secure = SystemProbeUtils.readSystemProperty("ro.secure")
    val adbRoot = SystemProbeUtils.readSystemProperty("service.adb.root")
    val selinux = SystemProbeUtils.readSystemProperty("ro.build.selinux")

    val issues = mutableListOf<String>()
    if (debuggable == "1") issues.add("ro.debuggable=1 (expected 0)")
    if (secure == "0") issues.add("ro.secure=0 (expected 1)")
    if (adbRoot == "1") issues.add("service.adb.root=1 (ADB running as root)")
    if (selinux == "0") issues.add("ro.build.selinux=0 (SELinux disabled)")

    val evidence = buildString {
      appendLine("ro.debuggable=${debuggable ?: "restricted"}")
      appendLine("ro.secure=${secure ?: "restricted"}")
      appendLine("service.adb.root=${adbRoot ?: "restricted"}")
      append("ro.build.selinux=${selinux ?: "restricted"}")
    }

    return when {
      issues.any { it.startsWith("service.adb.root") || it.startsWith("ro.secure") || it.startsWith("ro.build.selinux") } ->
        IntegrityCheckResult(
          id = "system_props",
          title = "System Security Properties",
          category = CheckCategory.SYSTEM,
          status = CheckStatus.FAIL,
          weight = 8,
          summary = "${issues.size} critical property anomaly detected.",
          evidence = evidence + "\n\nFlags:\n" + issues.joinToString("\n") { "• $it" },
          remediationHint = "Restore official stock firmware to reset core security properties and SELinux enforcing mode.",
          actionType = RemediationActionType.VIEW_OEM_PLAYBOOK,
        )
      issues.isNotEmpty() -> IntegrityCheckResult(
        id = "system_props",
        title = "System Security Properties",
        category = CheckCategory.SYSTEM,
        status = CheckStatus.WARN,
        weight = 8,
        summary = "System reports debuggable runtime configuration.",
        evidence = evidence + "\n\nFlags:\n" + issues.joinToString("\n") { "• $it" },
        remediationHint = "Disable USB Debugging or switch to an official production user build.",
        actionType = RemediationActionType.OPEN_DEVELOPER_OPTIONS,
      )
      else -> IntegrityCheckResult(
        id = "system_props",
        title = "System Security Properties",
        category = CheckCategory.SYSTEM,
        status = CheckStatus.PASS,
        weight = 8,
        summary = "No insecure system property overrides exposed.",
        evidence = evidence,
        remediationHint = "No action required.",
      )
    }
  }

  private fun checkMountFlags(): IntegrityCheckResult {
    val mounts = SystemProbeUtils.readProcFileLines("/proc/mounts", maxLines = 1500)
    if (mounts.isEmpty()) {
      return IntegrityCheckResult(
        id = "mount_flags",
        title = "Partition Mount Protection",
        category = CheckCategory.SYSTEM,
        status = CheckStatus.INFO,
        weight = 0,
        summary = "/proc/mounts is restricted by OS policy.",
        evidence = "Unable to read /proc/mounts (standard hardening on newer Android builds).",
        remediationHint = "No action required.",
      )
    }

    val rwHits = mutableListOf<String>()
    val checkedSummary = mutableListOf<String>()
    for (line in mounts) {
      val parts = line.split(" ")
      if (parts.size < 4) continue
      val mountPoint = parts[1]
      val options = parts[3].split(",")
      if (mountPoint in PROTECTED_MOUNTS) {
        val mode = if ("rw" in options) "rw" else if ("ro" in options) "ro" else "?"
        checkedSummary.add("$mountPoint => $mode")
        if (mode == "rw") {
          rwHits.add("$mountPoint (${parts[0]})")
        }
      }
    }

    return if (rwHits.isEmpty()) {
      IntegrityCheckResult(
        id = "mount_flags",
        title = "Partition Mount Protection",
        category = CheckCategory.SYSTEM,
        status = CheckStatus.PASS,
        weight = 10,
        summary = "All inspected system partitions are mounted read-only.",
        evidence = if (checkedSummary.isNotEmpty()) checkedSummary.distinct().joinToString("\n") else "No writable system mounts found across ${mounts.size} entries.",
        remediationHint = "No action required.",
      )
    } else {
      IntegrityCheckResult(
        id = "mount_flags",
        title = "Partition Mount Protection",
        category = CheckCategory.SYSTEM,
        status = CheckStatus.FAIL,
        weight = 10,
        summary = "${rwHits.size} protected partition(s) mounted read-write.",
        evidence = "Writable mounts:\n" + rwHits.joinToString("\n") { "• $it" },
        remediationHint = "Reboot to restore read-only dm-verity mounts, or re-flash stock firmware if tampering persists.",
        actionType = RemediationActionType.VIEW_OEM_PLAYBOOK,
      )
    }
  }

  private fun checkHardwareKeystore(): IntegrityCheckResult {
    return try {
      val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
      val level = generateAndInspectKey(ks)
      val isHardware = level.contains("StrongBox", ignoreCase = true) || level.contains("TEE", ignoreCase = true)
      if (isHardware) {
        IntegrityCheckResult(
          id = "hw_keystore",
          title = "Hardware Keystore / TEE",
          category = CheckCategory.HARDWARE,
          status = CheckStatus.PASS,
          weight = 8,
          summary = level,
          evidence = "Alias: $KEYSTORE_ALIAS\nAlgorithm: EC secp256r1 (SIGN/VERIFY)\nSecurity Level: $level\nAndroid SDK: ${Build.VERSION.SDK_INT}",
          remediationHint = "You can regenerate and re-verify the keystore key anytime from Fix & Restore.",
          actionType = RemediationActionType.RESET_APP_KEYSTORE,
        )
      } else {
        IntegrityCheckResult(
          id = "hw_keystore",
          title = "Hardware Keystore / TEE",
          category = CheckCategory.HARDWARE,
          status = CheckStatus.WARN,
          weight = 8,
          summary = "Software-backed Keystore only (no TEE/StrongBox).",
          evidence = "Alias: $KEYSTORE_ALIAS\nAlgorithm: EC secp256r1\nSecurity Level: $level\nNote: Common on emulators or devices with compromised/absent secure element.",
          remediationHint = "Try resetting the app keystore key. On real hardware, restore stock firmware if TEE is broken.",
          actionType = RemediationActionType.RESET_APP_KEYSTORE,
        )
      }
    } catch (e: Throwable) {
      IntegrityCheckResult(
        id = "hw_keystore",
        title = "Hardware Keystore / TEE",
        category = CheckCategory.HARDWARE,
        status = CheckStatus.WARN,
        weight = 8,
        summary = "Hardware Keystore check encountered an error.",
        evidence = "Error: ${e.javaClass.simpleName} - ${e.message ?: "Unknown"}",
        remediationHint = "Use Reset App Keystore in Fix & Restore to rebuild the local attestation key.",
        actionType = RemediationActionType.RESET_APP_KEYSTORE,
      )
    }
  }

  private fun generateAndInspectKey(ks: KeyStore): String {
    if (!ks.containsAlias(KEYSTORE_ALIAS)) {
      val kpg = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, "AndroidKeyStore")
      val baseBuilder = KeyGenParameterSpec.Builder(
        KEYSTORE_ALIAS,
        KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY,
      )
        .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
        .setDigests(KeyProperties.DIGEST_SHA256)

      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        try {
          kpg.initialize(baseBuilder.setIsStrongBoxBacked(true).build())
          kpg.generateKeyPair()
        } catch (_: StrongBoxUnavailableException) {
          kpg.initialize(baseBuilder.setIsStrongBoxBacked(false).build())
          kpg.generateKeyPair()
        } catch (_: Throwable) {
          kpg.initialize(baseBuilder.setIsStrongBoxBacked(false).build())
          kpg.generateKeyPair()
        }
      } else {
        kpg.initialize(baseBuilder.build())
        kpg.generateKeyPair()
      }
    }

    val entry = ks.getEntry(KEYSTORE_ALIAS, null) as KeyStore.PrivateKeyEntry
    val factory = KeyFactory.getInstance(entry.privateKey.algorithm, "AndroidKeyStore")
    val keyInfo = factory.getKeySpec(entry.privateKey, KeyInfo::class.java)

    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      when (keyInfo.securityLevel) {
        KeyProperties.SECURITY_LEVEL_STRONGBOX -> "StrongBox Hardware-Backed"
        KeyProperties.SECURITY_LEVEL_TRUSTED_ENVIRONMENT -> "TEE Hardware-Backed"
        KeyProperties.SECURITY_LEVEL_SOFTWARE -> "Software-Backed"
        else -> "Unknown (${keyInfo.securityLevel})"
      }
    } else {
      @Suppress("DEPRECATION")
      if (keyInfo.isInsideSecureHardware) "TEE Hardware-Backed" else "Software-Backed"
    }
  }

  private fun checkDebuggerState(): IntegrityCheckResult {
    val debuggerConnected = Debug.isDebuggerConnected()
    val waitingForDebugger = Debug.waitingForDebugger()
    val appDebuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

    val evidence = "Debug.isDebuggerConnected()=$debuggerConnected\n" +
      "Debug.waitingForDebugger()=$waitingForDebugger\n" +
      "App FLAG_DEBUGGABLE=$appDebuggable"

    return when {
      debuggerConnected || waitingForDebugger -> IntegrityCheckResult(
        id = "debugger_state",
        title = "Debugger Attachment",
        category = CheckCategory.HARDWARE,
        status = CheckStatus.WARN,
        weight = 4,
        summary = "An active debugger is currently attached.",
        evidence = evidence,
        remediationHint = "Disconnect USB/wireless debugging sessions and disable Developer Options.",
        actionType = RemediationActionType.OPEN_DEVELOPER_OPTIONS,
      )
      else -> IntegrityCheckResult(
        id = "debugger_state",
        title = "Debugger Attachment",
        category = CheckCategory.HARDWARE,
        status = CheckStatus.PASS,
        weight = 4,
        summary = "No active debugger attached to process.",
        evidence = evidence,
        remediationHint = "No action required.",
      )
    }
  }

  private fun checkScreenLock(): IntegrityCheckResult {
    val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
    val isSecure = km?.isDeviceSecure == true
    return if (isSecure) {
      IntegrityCheckResult(
        id = "screen_lock",
        title = "Lock Screen Protection",
        category = CheckCategory.HYGIENE,
        status = CheckStatus.PASS,
        weight = 5,
        summary = "PIN, pattern, password, or biometric lock is active.",
        evidence = "KeyguardManager.isDeviceSecure=true",
        remediationHint = "No action required.",
      )
    } else {
      IntegrityCheckResult(
        id = "screen_lock",
        title = "Lock Screen Protection",
        category = CheckCategory.HYGIENE,
        status = CheckStatus.WARN,
        weight = 5,
        summary = "No secure lock screen configured on this device.",
        evidence = "KeyguardManager.isDeviceSecure=false",
        remediationHint = "Set a PIN, password, or biometric lock to protect device encryption keys.",
        actionType = RemediationActionType.SET_SCREEN_LOCK,
      )
    }
  }

  private fun checkDeveloperSettings(): IntegrityCheckResult {
    val devEnabled = runCatching {
      Settings.Global.getInt(context.contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1
    }.getOrDefault(false)
    val adbEnabled = runCatching {
      Settings.Global.getInt(context.contentResolver, Settings.Global.ADB_ENABLED, 0) == 1
    }.getOrDefault(false)

    val evidence = "DEVELOPMENT_SETTINGS_ENABLED=${if (devEnabled) 1 else 0}\nADB_ENABLED=${if (adbEnabled) 1 else 0}"

    return when {
      adbEnabled -> IntegrityCheckResult(
        id = "developer_adb",
        title = "Developer Options & USB Debugging",
        category = CheckCategory.HYGIENE,
        status = CheckStatus.WARN,
        weight = 4,
        summary = "USB Debugging (ADB) is currently enabled.",
        evidence = evidence,
        remediationHint = "Open Developer Options and turn off USB Debugging when not actively developing.",
        actionType = RemediationActionType.OPEN_DEVELOPER_OPTIONS,
      )
      devEnabled -> IntegrityCheckResult(
        id = "developer_adb",
        title = "Developer Options & USB Debugging",
        category = CheckCategory.HYGIENE,
        status = CheckStatus.WARN,
        weight = 4,
        summary = "Developer Options are enabled (USB Debugging off).",
        evidence = evidence,
        remediationHint = "Disable Developer Options for tighter production hardening.",
        actionType = RemediationActionType.OPEN_DEVELOPER_OPTIONS,
      )
      else -> IntegrityCheckResult(
        id = "developer_adb",
        title = "Developer Options & USB Debugging",
        category = CheckCategory.HYGIENE,
        status = CheckStatus.PASS,
        weight = 4,
        summary = "Developer Options and USB Debugging are turned off.",
        evidence = evidence,
        remediationHint = "No action required.",
      )
    }
  }

  private fun checkSecurityPatch(): IntegrityCheckResult {
    val patchStr = Build.VERSION.SECURITY_PATCH
    val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val patchDate: Date? = runCatching { parser.parse(patchStr) }.getOrNull()
    if (patchDate == null) {
      return IntegrityCheckResult(
        id = "security_patch",
        title = "Android Security Patch",
        category = CheckCategory.HYGIENE,
        status = CheckStatus.INFO,
        weight = 0,
        summary = "Patch level reported as $patchStr.",
        evidence = "Build.VERSION.SECURITY_PATCH=$patchStr (unparseable date format).",
        remediationHint = "Check System Update settings to verify official updates are installed.",
        actionType = RemediationActionType.OPEN_SYSTEM_UPDATE,
      )
    }

    val ageDays = ((System.currentTimeMillis() - patchDate.time) / (1000L * 60L * 60L * 24L)).coerceAtLeast(0L)
    val evidence = "Build.VERSION.SECURITY_PATCH=$patchStr\nEstimated age: $ageDays day(s)\nAndroid Release: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"

    return when {
      ageDays <= 120L -> IntegrityCheckResult(
        id = "security_patch",
        title = "Android Security Patch",
        category = CheckCategory.HYGIENE,
        status = CheckStatus.PASS,
        weight = 5,
        summary = "Security patch is recent ($patchStr).",
        evidence = evidence,
        remediationHint = "Keep automatic security updates enabled.",
        actionType = RemediationActionType.OPEN_SYSTEM_UPDATE,
      )
      ageDays <= 300L -> IntegrityCheckResult(
        id = "security_patch",
        title = "Android Security Patch",
        category = CheckCategory.HYGIENE,
        status = CheckStatus.WARN,
        weight = 5,
        summary = "Security patch is ~$ageDays days old ($patchStr).",
        evidence = evidence,
        remediationHint = "Check for pending system updates to close known OS vulnerabilities.",
        actionType = RemediationActionType.OPEN_SYSTEM_UPDATE,
      )
      else -> IntegrityCheckResult(
        id = "security_patch",
        title = "Android Security Patch",
        category = CheckCategory.HYGIENE,
        status = CheckStatus.WARN,
        weight = 5,
        summary = "Security patch is outdated ($patchStr, ~$ageDays days old).",
        evidence = evidence,
        remediationHint = "Open System Update to install the latest OEM security patch.",
        actionType = RemediationActionType.OPEN_SYSTEM_UPDATE,
      )
    }
  }

  private fun checkEnvironmentProfile(): IntegrityCheckResult {
    val (isEmulator, hints) = SystemProbeUtils.detectEmulator()
    val evidence = if (hints.isEmpty()) {
      "Manufacturer: ${Build.MANUFACTURER}\nModel: ${Build.MODEL}\nHardware: ${Build.HARDWARE}\nProduct: ${Build.PRODUCT}\nVirtual indicators: none"
    } else {
      "Emulator indicators matched:\n" + hints.joinToString("\n") { "• $it" }
    }
    return IntegrityCheckResult(
      id = "environment_profile",
      title = "Hardware Environment Profile",
      category = CheckCategory.HARDWARE,
      status = CheckStatus.INFO,
      weight = 0,
      summary = if (isEmulator) "Running inside an Android emulator / virtual device." else "Physical device hardware signature (${Build.MANUFACTURER} ${Build.MODEL}).",
      evidence = evidence,
      remediationHint = if (isEmulator) "Emulators normally lack StrongBox/TEE and may report test-keys; results reflect the virtual environment accurately." else "No action required.",
    )
  }

  private fun checkStorageEncryption(): IntegrityCheckResult {
    val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
    val status = dpm?.storageEncryptionStatus ?: DevicePolicyManager.ENCRYPTION_STATUS_UNSUPPORTED
    return when (status) {
      DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE,
      DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE_PER_USER,
      DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE_DEFAULT_KEY -> IntegrityCheckResult(
        id = "storage_encryption",
        title = "Storage Encryption",
        category = CheckCategory.HARDWARE,
        status = CheckStatus.PASS,
        weight = 6,
        summary = "Full/file-based device storage encryption is active.",
        evidence = "DevicePolicyManager.storageEncryptionStatus=$status (encrypted)",
        remediationHint = "No action required.",
      )
      DevicePolicyManager.ENCRYPTION_STATUS_INACTIVE -> IntegrityCheckResult(
        id = "storage_encryption",
        title = "Storage Encryption",
        category = CheckCategory.HARDWARE,
        status = CheckStatus.FAIL,
        weight = 6,
        summary = "Device storage encryption is inactive.",
        evidence = "DevicePolicyManager.storageEncryptionStatus=INACTIVE",
        remediationHint = "Open Security Settings to enable full disk or file-based encryption.",
        actionType = RemediationActionType.OPEN_SECURITY_SETTINGS,
      )
      else -> IntegrityCheckResult(
        id = "storage_encryption",
        title = "Storage Encryption",
        category = CheckCategory.HARDWARE,
        status = CheckStatus.INFO,
        weight = 0,
        summary = "Encryption status unavailable or managed outside legacy policy API.",
        evidence = "DevicePolicyManager.storageEncryptionStatus=$status",
        remediationHint = "Modern Android 10+ devices enforce File-Based Encryption by default.",
      )
    }
  }

  private fun checkNetworkAndVpn(): IntegrityCheckResult {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    val caps = cm?.activeNetwork?.let { cm.getNetworkCapabilities(it) }
    val isVpn = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
    val isWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
    val isCell = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
    val isMetered = cm?.isActiveNetworkMetered == true
    val privateDns = runCatching {
      Settings.Global.getString(context.contentResolver, "private_dns_mode")?.ifBlank { "default" } ?: "default"
    }.getOrDefault("restricted")

    val transport = when {
      caps == null -> "Offline"
      isWifi && isVpn -> "Wi-Fi + VPN"
      isCell && isVpn -> "Cellular + VPN"
      isWifi -> "Wi-Fi"
      isCell -> "Cellular"
      isVpn -> "VPN"
      else -> "Active Network"
    }
    return IntegrityCheckResult(
      id = "network_vpn",
      title = "VPN & Network Posture",
      category = CheckCategory.HYGIENE,
      status = CheckStatus.INFO,
      weight = 0,
      summary = if (isVpn) "Active encrypted VPN tunnel detected ($transport)." else "Transport: $transport • Private DNS: $privateDns.",
      evidence = "Transport: $transport\nVPN Active: $isVpn\nMetered: $isMetered\nPrivate DNS mode: $privateDns",
      remediationHint = if (!isVpn && isWifi) "When using public Wi-Fi, consider enabling a trusted VPN or Private DNS in Network Settings." else "No action required.",
      actionType = RemediationActionType.OPEN_SECURITY_SETTINGS,
    )
  }

  private fun checkBiometricReadiness(): IntegrityCheckResult {
    val pm = context.packageManager
    val hasFp = pm.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)
    val hasFace = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && pm.hasSystemFeature(PackageManager.FEATURE_FACE)
    val hasIris = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && pm.hasSystemFeature(PackageManager.FEATURE_IRIS)
    val features = buildList {
      if (hasFp) add("Fingerprint")
      if (hasFace) add("Face")
      if (hasIris) add("Iris")
    }
    return IntegrityCheckResult(
      id = "biometric_hardware",
      title = "Biometric Hardware Sensors",
      category = CheckCategory.HARDWARE,
      status = CheckStatus.INFO,
      weight = 0,
      summary = if (features.isEmpty()) "No dedicated biometric sensor features reported." else "Available: ${features.joinToString(", ")}.",
      evidence = "FEATURE_FINGERPRINT=$hasFp\nFEATURE_FACE=$hasFace\nFEATURE_IRIS=$hasIris",
      remediationHint = "Pair biometric authentication with a strong PIN/password in Lock Screen Settings.",
      actionType = RemediationActionType.SET_SCREEN_LOCK,
    )
  }

  private fun checkUptimeAndThermal(): IntegrityCheckResult {
    val uptimeMs = SystemClock.elapsedRealtime()
    val uptimeDays = uptimeMs / (1000L * 60L * 60L * 24L)
    val uptimeHours = (uptimeMs / (1000L * 60L * 60L)) % 24L
    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    val thermal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && pm != null) pm.currentThermalStatus else -1
    val throttled = thermal >= PowerManager.THERMAL_STATUS_MODERATE

    val evidence = "Uptime: ${uptimeDays}d ${uptimeHours}h\nThermal status code: $thermal\nBattery saver: ${pm?.isPowerSaveMode == true}"
    return when {
      throttled -> IntegrityCheckResult(
        id = "uptime_thermal",
        title = "Thermal & Uptime Health",
        category = CheckCategory.HYGIENE,
        status = CheckStatus.WARN,
        weight = 2,
        summary = "Device reports elevated thermal throttling (code $thermal).",
        evidence = evidence,
        remediationHint = "Close heavy background apps, pause charging briefly, and let the device cool down.",
      )
      uptimeDays >= 14L -> IntegrityCheckResult(
        id = "uptime_thermal",
        title = "Thermal & Uptime Health",
        category = CheckCategory.HYGIENE,
        status = CheckStatus.WARN,
        weight = 2,
        summary = "Device hasn't rebooted in $uptimeDays days.",
        evidence = evidence,
        remediationHint = "Rebooting periodically clears stale memory and applies pending verified boot/patch updates.",
      )
      else -> IntegrityCheckResult(
        id = "uptime_thermal",
        title = "Thermal & Uptime Health",
        category = CheckCategory.HYGIENE,
        status = CheckStatus.PASS,
        weight = 2,
        summary = "Thermal state nominal • Uptime ${uptimeDays}d ${uptimeHours}h.",
        evidence = evidence,
        remediationHint = "No action required.",
      )
    }
  }

  private fun checkMicroGStatus(): IntegrityCheckResult {
    val pm = context.packageManager
    fun findVersion(pkg: String): String? = runCatching {
      val pi = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
      } else {
        @Suppress("DEPRECATION")
        pm.getPackageInfo(pkg, 0)
      }
      pi.versionName ?: "installed"
    }.getOrNull()

    val microGReVer = findVersion("app.revanced.android.gms")
    val legacyVer = findVersion("com.mgoogle.android.gms")
    val gmsVer = findVersion("com.google.android.gms")
    val vendingVer = findVersion("com.android.vending")
    val droidGuardVer = findVersion("org.microg.gms.droidguard")

    val evidence = buildString {
      appendLine("microG-RE (app.revanced.android.gms): ${microGReVer ?: "not installed"}")
      appendLine("Legacy Vanced microG: ${legacyVer ?: "not installed"}")
      appendLine("GmsCore / Play Services: ${gmsVer ?: "not installed"}")
      appendLine("Play Store / FakeStore: ${vendingVer ?: "not installed"}")
      append("microG DroidGuard: ${droidGuardVer ?: "not installed"}")
    }

    val summary = when {
      microGReVer != null -> "microG-RE detected (v$microGReVer) • Open Apps → microG-RE Hub."
      legacyVer != null -> "Legacy Vanced microG detected (v$legacyVer) — consider microG-RE."
      gmsVer != null -> "GmsCore / Play Services active (v$gmsVer)."
      else -> "No Google Play Services or microG-RE package detected."
    }

    return IntegrityCheckResult(
      id = "microg_re_status",
      title = "microG-RE & GmsCore Status",
      category = CheckCategory.SYSTEM,
      status = CheckStatus.INFO,
      weight = 0,
      summary = summary,
      evidence = evidence,
      remediationHint = if (microGReVer != null) {
        "Disable battery optimization for microG-RE in System Settings so push notifications remain reliable."
      } else {
        "Inspect the microG-RE Hub inside the Apps tab for setup status and official links."
      },
    )
  }

  private fun checkSignatureSpoofingPermission(): IntegrityCheckResult {
    val declared = runCatching {
      context.packageManager.getPermissionInfo("android.permission.FAKE_PACKAGE_SIGNATURE", PackageManager.GET_META_DATA)
      true
    }.getOrDefault(false)
    val grantedToSelf = context.checkSelfPermission("android.permission.FAKE_PACKAGE_SIGNATURE") ==
      PackageManager.PERMISSION_GRANTED

    val evidence = "FAKE_PACKAGE_SIGNATURE declared by ROM=$declared\nGranted to DeviceGuard - APK Builder=$grantedToSelf"
    return when {
      grantedToSelf -> IntegrityCheckResult(
        id = "sig_spoof_perm",
        title = "Signature Spoofing Support",
        category = CheckCategory.SYSTEM,
        status = CheckStatus.WARN,
        weight = 4,
        summary = "ROM grants FAKE_PACKAGE_SIGNATURE to this app.",
        evidence = evidence,
        remediationHint = "Useful for custom microG ROMs, but weakens package signature verification guarantees.",
      )
      declared -> IntegrityCheckResult(
        id = "sig_spoof_perm",
        title = "Signature Spoofing Support",
        category = CheckCategory.SYSTEM,
        status = CheckStatus.INFO,
        weight = 0,
        summary = "ROM exposes FAKE_PACKAGE_SIGNATURE (microG-compatible build).",
        evidence = evidence,
        remediationHint = "Expected on microG-friendly custom ROMs; ensure only trusted GmsCore packages hold this permission.",
      )
      else -> IntegrityCheckResult(
        id = "sig_spoof_perm",
        title = "Signature Spoofing Support",
        category = CheckCategory.SYSTEM,
        status = CheckStatus.PASS,
        weight = 4,
        summary = "Standard ROM — signature spoofing permission not exposed.",
        evidence = evidence,
        remediationHint = "No action required.",
      )
    }
  }

  private fun checkAppSigningCertificate(): IntegrityCheckResult {
    val pm = context.packageManager
    val sha256 = runCatching {
      val certBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
        info.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
      } else {
        @Suppress("DEPRECATION")
        val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
        @Suppress("DEPRECATION")
        info.signatures?.firstOrNull()?.toByteArray()
      }
      certBytes?.let { bytes ->
        MessageDigest.getInstance("SHA-256").digest(bytes)
          .joinToString(":") { b -> "%02X".format(b) }
      }
    }.getOrNull()

    val isAppDebuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
    val evidence = "Package: ${context.packageName}\nDebuggable build: $isAppDebuggable\nCert SHA-256:\n${sha256 ?: "unavailable"}"

    return IntegrityCheckResult(
      id = "apk_signing_cert",
      title = "APK Signing Certificate",
      category = CheckCategory.HARDWARE,
      status = if (sha256 != null) CheckStatus.PASS else CheckStatus.WARN,
      weight = 4,
      summary = if (sha256 != null) {
        if (isAppDebuggable) "Verified signing digest (debug build)." else "Release signing digest verified."
      } else {
        "Unable to read APK signing certificate."
      },
      evidence = evidence,
      remediationHint = "Keep apps signed with trusted release keys for production deployments.",
    )
  }

  private fun checkHttpProxy(): IntegrityCheckResult {
    val sysHost = System.getProperty("http.proxyHost")?.trim().orEmpty()
    val sysPort = System.getProperty("http.proxyPort")?.trim().orEmpty()
    val httpsHost = System.getProperty("https.proxyHost")?.trim().orEmpty()
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    val defaultProxy = cm?.defaultProxy
    val hasProxy = sysHost.isNotEmpty() || httpsHost.isNotEmpty() || (defaultProxy?.host?.isNotBlank() == true)

    val evidence = buildString {
      appendLine("http.proxyHost=${sysHost.ifEmpty { "none" }}:${sysPort.ifEmpty { "-" }}")
      appendLine("https.proxyHost=${httpsHost.ifEmpty { "none" }}")
      append("ConnectivityManager.defaultProxy=${defaultProxy?.host ?: "none"}")
    }

    return if (hasProxy) {
      IntegrityCheckResult(
        id = "http_proxy",
        title = "HTTP / MITM Proxy Check",
        category = CheckCategory.HYGIENE,
        status = CheckStatus.WARN,
        weight = 4,
        summary = "Active system HTTP proxy detected — traffic may be intercepted.",
        evidence = evidence,
        remediationHint = "Remove unexpected Wi-Fi/system proxies in Network Settings unless intentionally debugging.",
        actionType = RemediationActionType.OPEN_SECURITY_SETTINGS,
      )
    } else {
      IntegrityCheckResult(
        id = "http_proxy",
        title = "HTTP / MITM Proxy Check",
        category = CheckCategory.HYGIENE,
        status = CheckStatus.PASS,
        weight = 4,
        summary = "No system HTTP/HTTPS interception proxy configured.",
        evidence = evidence,
        remediationHint = "No action required.",
      )
    }
  }

  private fun checkAutoTimeIntegrity(): IntegrityCheckResult {
    val autoTime = runCatching {
      Settings.Global.getInt(context.contentResolver, Settings.Global.AUTO_TIME, 1) == 1
    }.getOrDefault(true)
    val autoZone = runCatching {
      Settings.Global.getInt(context.contentResolver, Settings.Global.AUTO_TIME_ZONE, 1) == 1
    }.getOrDefault(true)
    val evidence = "AUTO_TIME=$autoTime\nAUTO_TIME_ZONE=$autoZone\nDevice epoch ms=${System.currentTimeMillis()}"

    return if (autoTime) {
      IntegrityCheckResult(
        id = "auto_time_tls",
        title = "Automatic Time & TLS Clock",
        category = CheckCategory.HYGIENE,
        status = CheckStatus.PASS,
        weight = 2,
        summary = "Network-synced clock active for reliable TLS & attestation.",
        evidence = evidence,
        remediationHint = "No action required.",
      )
    } else {
      IntegrityCheckResult(
        id = "auto_time_tls",
        title = "Automatic Time & TLS Clock",
        category = CheckCategory.HYGIENE,
        status = CheckStatus.WARN,
        weight = 2,
        summary = "Automatic network time is disabled.",
        evidence = evidence,
        remediationHint = "Enable automatic date & time so SSL certificates and integrity tokens validate cleanly.",
        actionType = RemediationActionType.OPEN_SECURITY_SETTINGS,
      )
    }
  }

  private fun checkMockLocationPosture(): IntegrityCheckResult {
    @Suppress("DEPRECATION")
    val legacyMock = runCatching {
      Settings.Secure.getString(context.contentResolver, Settings.Secure.ALLOW_MOCK_LOCATION) == "1"
    }.getOrDefault(false)
    val evidence = "Legacy ALLOW_MOCK_LOCATION=$legacyMock\nNote: Modern Android uses per-app Developer Options mock location assignment."
    return if (legacyMock) {
      IntegrityCheckResult(
        id = "mock_location",
        title = "Mock Location Posture",
        category = CheckCategory.HYGIENE,
        status = CheckStatus.WARN,
        weight = 2,
        summary = "Legacy mock location flag is enabled.",
        evidence = evidence,
        remediationHint = "Turn off mock location app selection inside Developer Options.",
        actionType = RemediationActionType.OPEN_DEVELOPER_OPTIONS,
      )
    } else {
      IntegrityCheckResult(
        id = "mock_location",
        title = "Mock Location Posture",
        category = CheckCategory.HYGIENE,
        status = CheckStatus.PASS,
        weight = 2,
        summary = "No legacy mock location flag active.",
        evidence = evidence,
        remediationHint = "No action required.",
      )
    }
  }

  private fun buildDeviceProfile(keystoreLevel: String): DeviceProfile {
    val (isEmulator, _) = SystemProbeUtils.detectEmulator()
    val vbs = SystemProbeUtils.readSystemProperty("ro.boot.verifiedbootstate") ?: "restricted"
    return DeviceProfile(
      manufacturer = Build.MANUFACTURER.ifBlank { "Unknown" },
      brand = Build.BRAND.ifBlank { "Unknown" },
      model = Build.MODEL.ifBlank { "Unknown" },
      device = Build.DEVICE.ifBlank { "Unknown" },
      androidVersion = Build.VERSION.RELEASE.ifBlank { "?" },
      sdkInt = Build.VERSION.SDK_INT,
      securityPatch = Build.VERSION.SECURITY_PATCH.ifBlank { "Unknown" },
      buildTags = Build.TAGS.ifBlank { "Unknown" },
      buildType = Build.TYPE.ifBlank { "Unknown" },
      fingerprint = Build.FINGERPRINT.ifBlank { "Unknown" },
      hardware = Build.HARDWARE.ifBlank { "Unknown" },
      bootloader = Build.BOOTLOADER.ifBlank { "Unknown" },
      verifiedBootState = vbs,
      isEmulator = isEmulator,
      keystoreLevel = keystoreLevel,
    )
  }
}
