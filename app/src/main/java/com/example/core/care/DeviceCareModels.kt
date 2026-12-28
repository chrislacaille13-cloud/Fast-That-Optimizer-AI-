package com.example.core.care

data class BatteryTelemetry(
  val levelPercent: Int,
  val isCharging: Boolean,
  val statusLabel: String,
  val healthLabel: String,
  val plugLabel: String,
  val temperatureC: Float,
  val voltageMv: Int,
  val technology: String,
  val isPowerSaveMode: Boolean,
  val isIgnoringOptimizations: Boolean,
)

data class MemoryTelemetry(
  val totalBytes: Long,
  val availableBytes: Long,
  val usedBytes: Long,
  val usedPercent: Int,
  val isLowMemory: Boolean,
  val thresholdBytes: Long,
)

data class StorageTelemetry(
  val totalBytes: Long,
  val freeBytes: Long,
  val usedBytes: Long,
  val usedPercent: Int,
  val isLowSpace: Boolean,
)

data class SystemRuntimeTelemetry(
  val cpuCores: Int,
  val supportedAbis: List<String>,
  val uptimeMillis: Long,
  val thermalStatus: String,
  val isThermallyThrottled: Boolean,
  val screenRefreshHz: Float,
  val screenResolution: String,
  val appCacheBytes: Long,
  val sensorCount: Int,
  val sensorNames: List<String>,
)

data class NetworkPosture(
  val isConnected: Boolean,
  val transportLabel: String,
  val isVpnActive: Boolean,
  val isMetered: Boolean,
  val privateDnsMode: String,
)

data class DeviceCareSnapshot(
  val timestampMillis: Long,
  val overallCareScore: Int,
  val battery: BatteryTelemetry,
  val memory: MemoryTelemetry,
  val storage: StorageTelemetry,
  val runtime: SystemRuntimeTelemetry,
  val network: NetworkPosture,
)
