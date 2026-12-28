package com.example.core.care

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.os.SystemClock
import android.provider.Settings
import android.view.Display
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class DeviceCareMonitor(private val context: Context) {

  suspend fun collectSnapshot(): DeviceCareSnapshot = withContext(Dispatchers.IO) {
    val battery = readBattery()
    val memory = readMemory()
    val storage = readStorage()
    val runtime = readRuntime()
    val network = readNetwork()
    val score = calculateCareScore(battery, memory, storage, runtime)

    DeviceCareSnapshot(
      timestampMillis = System.currentTimeMillis(),
      overallCareScore = score,
      battery = battery,
      memory = memory,
      storage = storage,
      runtime = runtime,
      network = network,
    )
  }

  private fun calculateCareScore(
    battery: BatteryTelemetry,
    memory: MemoryTelemetry,
    storage: StorageTelemetry,
    runtime: SystemRuntimeTelemetry,
  ): Int {
    var score = 100
    if (battery.healthLabel == "Overheat" || battery.healthLabel == "Dead" || battery.healthLabel == "Over Voltage") {
      score -= 22
    } else if (battery.temperatureC >= 43f) {
      score -= 10
    }
    if (battery.levelPercent <= 15 && !battery.isCharging) score -= 6
    if (memory.isLowMemory) score -= 18
    else if (memory.usedPercent >= 90) score -= 12
    else if (memory.usedPercent >= 80) score -= 6
    if (storage.usedPercent >= 95) score -= 22
    else if (storage.usedPercent >= 85) score -= 12
    else if (storage.usedPercent >= 75) score -= 5
    if (runtime.isThermallyThrottled) score -= 14
    val uptimeDays = runtime.uptimeMillis / (1000L * 60L * 60L * 24L)
    if (uptimeDays >= 14L) score -= 6
    return score.coerceIn(0, 100)
  }

  private fun readBattery(): BatteryTelemetry {
    val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    val pct = if (level >= 0 && scale > 0) (level * 100 / scale).coerceIn(0, 100) else 0

    val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val statusLabel = when (status) {
      BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
      BatteryManager.BATTERY_STATUS_FULL -> "Full"
      BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
      BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not Charging"
      else -> "Unknown"
    }
    val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL

    val health = intent?.getIntExtra(BatteryManager.EXTRA_HEALTH, -1) ?: -1
    val healthLabel = when (health) {
      BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
      BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
      BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
      BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over Voltage"
      BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
      BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> "Failure"
      else -> "Unknown"
    }

    val plug = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
    val plugLabel = when (plug) {
      BatteryManager.BATTERY_PLUGGED_AC -> "AC Adapter"
      BatteryManager.BATTERY_PLUGGED_USB -> "USB"
      BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
      BatteryManager.BATTERY_PLUGGED_DOCK -> "Dock"
      else -> "Battery"
    }

    val tempTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
    val voltageMv = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
    val tech = intent?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY)?.ifBlank { "Unknown" } ?: "Unknown"

    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    val powerSave = pm?.isPowerSaveMode == true
    val ignoringOpt = pm?.isIgnoringBatteryOptimizations(context.packageName) == true

    return BatteryTelemetry(
      levelPercent = pct,
      isCharging = isCharging,
      statusLabel = statusLabel,
      healthLabel = healthLabel,
      plugLabel = plugLabel,
      temperatureC = tempTenths / 10f,
      voltageMv = voltageMv,
      technology = tech,
      isPowerSaveMode = powerSave,
      isIgnoringOptimizations = ignoringOpt,
    )
  }

  private fun readMemory(): MemoryTelemetry {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val info = ActivityManager.MemoryInfo()
    am?.getMemoryInfo(info)
    val total = info.totalMem.coerceAtLeast(1L)
    val avail = info.availMem.coerceIn(0L, total)
    val used = (total - avail).coerceAtLeast(0L)
    val usedPct = ((used * 100L) / total).toInt().coerceIn(0, 100)
    return MemoryTelemetry(
      totalBytes = total,
      availableBytes = avail,
      usedBytes = used,
      usedPercent = usedPct,
      isLowMemory = info.lowMemory,
      thresholdBytes = info.threshold,
    )
  }

  private fun readStorage(): StorageTelemetry {
    return runCatching {
      val stat = StatFs(Environment.getDataDirectory().path)
      val total = stat.totalBytes.coerceAtLeast(1L)
      val free = stat.availableBytes.coerceIn(0L, total)
      val used = (total - free).coerceAtLeast(0L)
      val usedPct = ((used * 100L) / total).toInt().coerceIn(0, 100)
      StorageTelemetry(
        totalBytes = total,
        freeBytes = free,
        usedBytes = used,
        usedPercent = usedPct,
        isLowSpace = usedPct >= 88,
      )
    }.getOrElse {
      StorageTelemetry(0L, 0L, 0L, 0, false)
    }
  }

  private fun readRuntime(): SystemRuntimeTelemetry {
    val cores = Runtime.getRuntime().availableProcessors()
    val abis = Build.SUPPORTED_ABIS.toList()
    val uptime = SystemClock.elapsedRealtime()

    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    val (thermalLabel, throttled) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && pm != null) {
      when (pm.currentThermalStatus) {
        PowerManager.THERMAL_STATUS_NONE -> "Nominal" to false
        PowerManager.THERMAL_STATUS_LIGHT -> "Light Warm" to false
        PowerManager.THERMAL_STATUS_MODERATE -> "Moderate" to true
        PowerManager.THERMAL_STATUS_SEVERE -> "Severe Heat" to true
        PowerManager.THERMAL_STATUS_CRITICAL -> "Critical" to true
        PowerManager.THERMAL_STATUS_EMERGENCY -> "Emergency" to true
        PowerManager.THERMAL_STATUS_SHUTDOWN -> "Shutdown Risk" to true
        else -> "Nominal" to false
      }
    } else {
      "API 29+ required" to false
    }

    val dm = context.getSystemService(DisplayManager::class.java)
    val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
    val refreshHz = display?.refreshRate ?: 60f
    val metrics = context.resources.displayMetrics
    val resolution = "${metrics.widthPixels} × ${metrics.heightPixels} (${metrics.densityDpi} dpi)"

    val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    val sensors = sm?.getSensorList(Sensor.TYPE_ALL).orEmpty()
    val sensorNames = sensors.map { it.name }.distinct().sorted().take(24)

    return SystemRuntimeTelemetry(
      cpuCores = cores,
      supportedAbis = abis,
      uptimeMillis = uptime,
      thermalStatus = thermalLabel,
      isThermallyThrottled = throttled,
      screenRefreshHz = refreshHz,
      screenResolution = resolution,
      appCacheBytes = folderSize(context.cacheDir),
      sensorCount = sensors.size,
      sensorNames = sensorNames,
    )
  }

  private fun readNetwork(): NetworkPosture {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    val activeNet = cm?.activeNetwork
    val caps = activeNet?.let { cm.getNetworkCapabilities(it) }
    val isConnected = caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    val isVpn = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
    val transport = when {
      caps == null -> "Offline"
      caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> if (isVpn) "Wi-Fi + VPN" else "Wi-Fi"
      caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> if (isVpn) "Cellular + VPN" else "Cellular"
      caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> if (isVpn) "Ethernet + VPN" else "Ethernet"
      isVpn -> "VPN"
      else -> "Connected"
    }
    val isMetered = cm?.isActiveNetworkMetered == true
    val privateDns = runCatching {
      Settings.Global.getString(context.contentResolver, "private_dns_mode")?.ifBlank { "default" } ?: "default"
    }.getOrDefault("restricted")

    return NetworkPosture(
      isConnected = isConnected,
      transportLabel = transport,
      isVpnActive = isVpn,
      isMetered = isMetered,
      privateDnsMode = privateDns,
    )
  }

  private fun folderSize(dir: File): Long {
    if (!dir.exists()) return 0L
    var total = 0L
    dir.listFiles()?.forEach { file ->
      total += if (file.isDirectory) folderSize(file) else file.length()
    }
    return total
  }
}
