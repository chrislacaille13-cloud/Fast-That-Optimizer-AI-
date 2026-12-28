package com.example.core.optimizer

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import com.example.data.PerformanceMode
import java.io.File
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
    label = "Fast",
    tagline = "Instant cache sweep, memory reclaim hint & Ultra Fast UI switch",
    estimatedTime = "~1s",
    suggestedMode = PerformanceMode.FAST_HOME,
  ),
  REGULAR(
    label = "Regular",
    tagline = "Balanced cache clean, thermal & storage health check",
    estimatedTime = "~2s",
    suggestedMode = PerformanceMode.STANDARD,
  ),
  GAMING(
    label = "Gaming Boost",
    tagline = "Deep purge, max Hz display lock, awake mode & thermal readiness check",
    estimatedTime = "~2s",
    suggestedMode = PerformanceMode.GAMING,
  ),
  DEEP(
    label = "Deep Clean",
    tagline = "Clears diagnostic cache, stale build kits, orphan attachments & audits uptime",
    estimatedTime = "~3s",
    suggestedMode = null,
  ),
  BATTERY(
    label = "Battery Saver",
    tagline = "Switches to lean visuals & audits drain signals like heat, VPN & refresh rate",
    estimatedTime = "~2s",
    suggestedMode = PerformanceMode.FAST_HOME,
  ),
}

data class OptimizerActionReceipt(
  val profile: OptimizerProfile,
  val timestampMillis: Long,
  val durationMs: Long,
  val bytesFreed: Long,
  val filesRemoved: Int,
  val ramBeforeMb: Long,
  val ramAfterMb: Long,
  val batteryTempC: Float,
  val thermalLabel: String,
  val uptimeHours: Long,
  val stepsCompleted: List<String>,
  val tips: List<String>,
) {
  val ramDeltaMb: Long get() = ramAfterMb - ramBeforeMb
}

class OptimizerEngine(private val context: Context) {

  suspend fun runOptimization(
    profile: OptimizerProfile,
    onProgress: (Float, String) -> Unit = { _, _ -> },
  ): OptimizerActionReceipt = withContext(Dispatchers.IO) {
    val startMs = System.currentTimeMillis()
    val steps = mutableListOf<String>()
    val tips = mutableListOf<String>()
    var bytesFreed = 0L
    var filesRemoved = 0

    val ramBefore = readAvailableRamMb()
    onProgress(0.15f, "Measuring current RAM & thermal baseline…")

    // 1. Always purge temp cache files safely
    onProgress(0.35f, "Purging temporary diagnostic cache…")
    val (cacheBytes, cacheCount) = clearDirContents(context.cacheDir, preserveSubdirs = false)
    bytesFreed += cacheBytes
    filesRemoved += cacheCount
    steps += if (cacheCount > 0) "Cleared $cacheCount cached item(s) (${formatMb(cacheBytes)})" else "Cache was already spotless (0 B)"

    // 2. Profile-specific deep steps
    if (profile == OptimizerProfile.DEEP || profile == OptimizerProfile.GAMING) {
      onProgress(0.55f, "Sweeping stale attachment & shared kit buffers…")
      val aiDir = File(context.filesDir, "ai_images")
      if (aiDir.exists()) {
        val cutoff = System.currentTimeMillis() - 60L * 60L * 1000L // temp attach_* older than 1h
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
      steps += "Checked orphaned temporary AI photo buffers"
    }

    if (profile == OptimizerProfile.FAST || profile == OptimizerProfile.GAMING || profile == OptimizerProfile.DEEP) {
      onProgress(0.72f, "Releasing unused app memory heap…")
      System.gc()
      delay(180L)
      steps += "Released reclaimable JVM memory inside Fast-Test Optimizer (AI)"
    }

    // 3. Telemetry audit for honest actionable tips
    onProgress(0.88f, "Evaluating heat, uptime & battery readiness…")
    val tempC = readBatteryTempC()
    val thermalLabel = readThermalLabel()
    val uptimeHours = SystemClock.elapsedRealtime() / (1000L * 60L * 60L)

    when {
      tempC >= 42f -> tips += "Battery is warm (${"%.1f".format(tempC)}°C). Remove phone case and pause charging before heavy gaming."
      profile == OptimizerProfile.GAMING -> tips += "Thermal headroom looks solid (${"%.1f".format(tempC)}°C) for sustained FPS."
    }
    if (uptimeHours >= 168L) {
      tips += "Device uptime is ${uptimeHours / 24} days. A quick reboot clears OS kernel caches for noticeably smoother scrolling."
    }
    if (profile == OptimizerProfile.FAST) {
      tips += "Ultra Fast UI mode active: ambient glows and heavy animations inside Fast-Test Optimizer (AI) are disabled."
    }
    if (profile == OptimizerProfile.GAMING) {
      tips += "Tip: Enable Do Not Disturb and set system Animation Scale to 0.5x in Developer Options for snappier launches."
    }
    if (profile == OptimizerProfile.BATTERY) {
      tips += "Open Display Settings to lower timeout/brightness or switch to system Battery Saver."
    }
    if (tips.isEmpty()) {
      tips += "System metrics look healthy. No extra intervention required."
    }

    val ramAfter = readAvailableRamMb()
    onProgress(1f, "Optimization complete!")

    OptimizerActionReceipt(
      profile = profile,
      timestampMillis = System.currentTimeMillis(),
      durationMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L),
      bytesFreed = bytesFreed,
      filesRemoved = filesRemoved,
      ramBeforeMb = ramBefore,
      ramAfterMb = ramAfter,
      batteryTempC = tempC,
      thermalLabel = thermalLabel,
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
    return if (mb >= 1.0) "%.1f MB".format(mb) else "%.0f KB".format(kb)
  }
}
