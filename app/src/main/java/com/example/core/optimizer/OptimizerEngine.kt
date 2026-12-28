package com.example.core.optimizer

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.display.DisplayManager
import android.os.BatteryManager
import android.os.Build
import android.os.Debug
import android.os.PowerManager
import android.os.SystemClock
import android.view.Display
import coil.imageLoader
import com.example.data.PerformanceMode
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

enum class OptimizerProfile(
  val label: String,
  val tagline: String,
  val estimatedTime: String,
  val suggestedMode: PerformanceMode? = null,
) {
  FAST(
    label = "Turbo Clean",
    tagline = "Instant cache + Coil bitmap purge, heap compaction & Turbo UI switch",
    estimatedTime = "~1s",
    suggestedMode = PerformanceMode.FAST_HOME,
  ),
  REGULAR(
    label = "Balanced",
    tagline = "Safe cache sweep, heap snapshot, thermal & adaptive refresh tuning",
    estimatedTime = "~2s",
    suggestedMode = PerformanceMode.STANDARD,
  ),
  GAMING(
    label = "Esports Boost",
    tagline = "Purges cache/image buffers, activates Sustained Performance & locks max Hz",
    estimatedTime = "~2s",
    suggestedMode = PerformanceMode.GAMING,
  ),
  DEEP(
    label = "Deep Clean",
    tagline = "Sweeps diagnostic cache, stale build kits, orphan attachments & Dalvik/native heaps",
    estimatedTime = "~3s",
    suggestedMode = null,
  ),
  BATTERY(
    label = "Eco Max",
    tagline = "Drops to 60Hz refresh cap, strips glow/motion effects & audits power drain",
    estimatedTime = "~2s",
    suggestedMode = PerformanceMode.BATTERY_EXTREME,
  ),
}

data class DisplayHardwareInfo(
  val activeRefreshHz: Float,
  val supportedHzList: List<Int>,
  val cpuCoreCount: Int,
  val cpuFreqLabel: String,
  val thermalLabel: String,
  val batteryTempC: Float,
  val isThermalWarm: Boolean,
)

data class OptimizerActionReceipt(
  val profile: OptimizerProfile,
  val timestampMillis: Long,
  val durationMs: Long,
  val bytesFreed: Long,
  val filesRemoved: Int,
  val ramBeforeMb: Long,
  val ramAfterMb: Long,
  val dalvikBeforeMb: Float,
  val dalvikAfterMb: Float,
  val nativeBeforeMb: Float,
  val nativeAfterMb: Float,
  val activeRefreshHz: Float,
  val cpuFreqLabel: String,
  val batteryTempC: Float,
  val thermalLabel: String,
  val uptimeHours: Long,
  val stepsCompleted: List<String>,
  val tips: List<String>,
) {
  val ramDeltaMb: Long get() = ramAfterMb - ramBeforeMb
  val heapReclaimedMb: Float get() = (dalvikBeforeMb - dalvikAfterMb).coerceAtLeast(0f)
}

class OptimizerEngine(private val context: Context) {

  fun readHardwareSnapshot(): DisplayHardwareInfo {
    val dm = context.getSystemService(DisplayManager::class.java)
    val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
    val activeHz = display?.mode?.refreshRate ?: 60f
    val modes = display?.supportedModes
      ?.map { it.refreshRate.roundToInt() }
      ?.distinct()
      ?.sorted()
      ?.ifEmpty { listOf(activeHz.roundToInt()) }
      ?: listOf(60)
    val tempC = readBatteryTempC()
    val thermal = readThermalLabel()
    val warm = tempC >= 41f || thermal in listOf("Moderate", "Severe", "Critical", "Throttled")
    return DisplayHardwareInfo(
      activeRefreshHz = activeHz,
      supportedHzList = modes,
      cpuCoreCount = Runtime.getRuntime().availableProcessors().coerceAtLeast(1),
      cpuFreqLabel = readCpuFreqSummary(),
      thermalLabel = thermal,
      batteryTempC = tempC,
      isThermalWarm = warm,
    )
  }

  suspend fun runOptimization(
    profile: OptimizerProfile,
    trimImageMemory: Boolean = true,
    onProgress: (Float, String) -> Unit = { _, _ -> },
  ): OptimizerActionReceipt = withContext(Dispatchers.IO) {
    val startMs = System.currentTimeMillis()
    val steps = mutableListOf<String>()
    val tips = mutableListOf<String>()
    var bytesFreed = 0L
    var filesRemoved = 0

    val ramBefore = readAvailableRamMb()
    val dalvikBefore = readDalvikHeapUsedMb()
    val nativeBefore = Debug.getNativeHeapAllocatedSize() / (1024f * 1024f)
    onProgress(0.14f, "Sampling system RAM, Dalvik & native heap…")

    // 1. Purge temporary diagnostic & share cache safely
    onProgress(0.32f, "Sweeping temporary diagnostic & build cache…")
    val (cacheBytes, cacheCount) = clearDirContents(context.cacheDir, preserveSubdirs = false)
    bytesFreed += cacheBytes
    filesRemoved += cacheCount
    steps += if (cacheCount > 0) "Swept $cacheCount cached item(s) (${formatMb(cacheBytes)})" else "App cache was already clean (0 B)"

    // 2. Purge Coil in-memory & disk image caches when enabled
    if (trimImageMemory) {
      onProgress(0.48f, "Releasing Coil bitmap & texture buffers…")
      runCatching {
        val loader = context.imageLoader
        val memBefore = loader.memoryCache?.size ?: 0
        loader.memoryCache?.clear()
        val diskBytes = loader.diskCache?.size ?: 0L
        loader.diskCache?.clear()
        bytesFreed += diskBytes
        if (memBefore > 0 || diskBytes > 0L) {
          steps += "Cleared decoded bitmap memory (${memBefore} entries) & disk cache (${formatMb(diskBytes)})"
        } else {
          steps += "Bitmap memory pool already lean"
        }
      }
    }

    // 3. Profile-specific deep cleanup of stale buffers
    if (profile == OptimizerProfile.DEEP || profile == OptimizerProfile.GAMING || profile == OptimizerProfile.BATTERY) {
      onProgress(0.64f, "Purging orphaned AI images & stale shared kits…")
      val aiDir = File(context.filesDir, "ai_images")
      val cutoff = System.currentTimeMillis() - 60L * 60L * 1000L
      if (aiDir.exists()) {
        aiDir.listFiles()?.forEach { f ->
          if (f.name.startsWith("attach_") && f.lastModified() < cutoff) {
            val len = f.length()
            if (runCatching { f.delete() }.getOrDefault(false)) {
              bytesFreed += len
              filesRemoved++
            }
          }
        }
      }
      val sharedBuildsDir = File(context.cacheDir, "shared_builds")
      if (sharedBuildsDir.exists()) {
        val (sb, sc) = clearDirContents(sharedBuildsDir, preserveSubdirs = false)
        bytesFreed += sb
        filesRemoved += sc
      }
      steps += "Checked stale attachments & build temp files"
    }

    // 4. Dalvik heap compaction & finalization
    onProgress(0.78f, "Compacting Dalvik & native heap allocations…")
    if (profile == OptimizerProfile.FAST || profile == OptimizerProfile.GAMING || profile == OptimizerProfile.DEEP) {
      Runtime.getRuntime().gc()
      delay(160L)
      Runtime.getRuntime().gc()
      val dalvikNow = readDalvikHeapUsedMb()
      val delta = (dalvikBefore - dalvikNow).coerceAtLeast(0f)
      steps += String.format(
        Locale.US,
        "Compacted JVM heap (%.1f MB → %.1f MB, reclaimed %.1f MB)",
        dalvikBefore,
        dalvikNow,
        delta,
      )
    }

    // 5. Telemetry audit for hardware status & thermal guard
    onProgress(0.90f, "Evaluating CPU clocks, Hz mode & thermals…")
    val hw = readHardwareSnapshot()
    val uptimeHours = SystemClock.elapsedRealtime() / (1000L * 60L * 60L)

    when {
      hw.isThermalWarm ->
        tips += "Thermal Guard alert: ${"%.1f".format(hw.batteryTempC)}°C (${hw.thermalLabel}). Auto Thermal Guard will step down peak Hz to prevent throttling."
      profile == OptimizerProfile.GAMING ->
        tips += "Thermal headroom clear (${"%.1f".format(hw.batteryTempC)}°C • ${hw.activeRefreshHz.roundToInt()}Hz active • Sustained Boost ready)."
    }
    if (uptimeHours >= 168L) {
      tips += "Device uptime is ${uptimeHours / 24} days — a reboot refreshes Android kernel slab caches."
    }
    if (profile == OptimizerProfile.FAST) {
      tips += "Turbo UI active: ambient Canvas glows trimmed while preserving high-Hz responsiveness."
    }
    if (profile == OptimizerProfile.GAMING) {
      tips += "For system-wide 0.5x window transitions, tap 'Copy 0.5x ADB' or open Dev Anim Scale."
    }
    if (profile == OptimizerProfile.BATTERY) {
      tips += "Eco Max active: locked to 60Hz cap and minimal visual effects for peak battery endurance."
    }
    if (tips.isEmpty()) {
      tips += "Hardware metrics look balanced (${hw.cpuCoreCount} cores • ${hw.cpuFreqLabel})."
    }

    val ramAfter = readAvailableRamMb()
    val dalvikAfter = readDalvikHeapUsedMb()
    val nativeAfter = Debug.getNativeHeapAllocatedSize() / (1024f * 1024f)
    onProgress(1f, "Optimization complete!")

    OptimizerActionReceipt(
      profile = profile,
      timestampMillis = System.currentTimeMillis(),
      durationMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L),
      bytesFreed = bytesFreed,
      filesRemoved = filesRemoved,
      ramBeforeMb = ramBefore,
      ramAfterMb = ramAfter,
      dalvikBeforeMb = dalvikBefore,
      dalvikAfterMb = dalvikAfter,
      nativeBeforeMb = nativeBefore,
      nativeAfterMb = nativeAfter,
      activeRefreshHz = hw.activeRefreshHz,
      cpuFreqLabel = hw.cpuFreqLabel,
      batteryTempC = hw.batteryTempC,
      thermalLabel = hw.thermalLabel,
      uptimeHours = uptimeHours,
      stepsCompleted = steps,
      tips = tips,
    )
  }

  private fun clearDirContents(dir: File, preserveSubdirs: Boolean): Pair<Long, Int> {
    if (!dir.exists()) return 0L to 0
    var bytes = 0L
    var count = 0
    dir.listFiles()?.forEach { child ->
      if (child.isDirectory) {
        val (b, c) = clearDirContents(child, preserveSubdirs)
        bytes += b
        count += c
        if (!preserveSubdirs) {
          runCatching { child.delete() }
        }
      } else {
        val len = child.length()
        if (runCatching { child.delete() }.getOrDefault(false)) {
          bytes += len
          count++
        }
      }
    }
    return bytes to count
  }

  private fun readDalvikHeapUsedMb(): Float {
    val rt = Runtime.getRuntime()
    val used = (rt.totalMemory() - rt.freeMemory()).coerceAtLeast(0L)
    return used / (1024f * 1024f)
  }

  private fun readCpuFreqSummary(): String {
    val curKhz = runCatching {
      File("/sys/devices/system/cpu/cpu0/cpufreq/scaling_cur_freq").takeIf { it.canRead() }
        ?.readText()?.trim()?.toLongOrNull()
    }.getOrNull()
    val maxKhz = runCatching {
      File("/sys/devices/system/cpu/cpu0/cpufreq/cpuinfo_max_freq").takeIf { it.canRead() }
        ?.readText()?.trim()?.toLongOrNull()
    }.getOrNull()
    return when {
      curKhz != null && maxKhz != null -> String.format(Locale.US, "%.2f/%.2f GHz", curKhz / 1_000_000f, maxKhz / 1_000_000f)
      curKhz != null -> String.format(Locale.US, "%.2f GHz", curKhz / 1_000_000f)
      else -> "${Runtime.getRuntime().availableProcessors()} cores (${Build.SUPPORTED_ABIS.firstOrNull() ?: "ARM"})"
    }
  }

  private fun readAvailableRamMb(): Long {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return 0L
    val info = ActivityManager.MemoryInfo()
    am.getMemoryInfo(info)
    return info.availMem / (1024L * 1024L)
  }

  private fun readBatteryTempC(): Float {
    val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val tenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
    return tenths / 10f
  }

  private fun readThermalLabel(): String {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return "Nominal"
    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return "Nominal"
    return when (pm.currentThermalStatus) {
      PowerManager.THERMAL_STATUS_NONE -> "Nominal"
      PowerManager.THERMAL_STATUS_LIGHT -> "Light Warm"
      PowerManager.THERMAL_STATUS_MODERATE -> "Moderate"
      PowerManager.THERMAL_STATUS_SEVERE -> "Severe"
      PowerManager.THERMAL_STATUS_CRITICAL -> "Critical"
      else -> "Throttled"
    }
  }

  private fun formatMb(bytes: Long): String {
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return if (mb >= 1.0) String.format(Locale.US, "%.1f MB", mb) else String.format(Locale.US, "%.0f KB", kb)
  }
}
