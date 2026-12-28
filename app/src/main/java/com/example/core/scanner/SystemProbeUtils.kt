package com.example.core.scanner

import android.os.Build
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

object SystemProbeUtils {

  fun readSystemProperty(key: String): String? {
    val fromExec = runCommandSafely(listOf("getprop", key), timeoutMs = 600L)
      ?.trim()
      ?.takeIf { it.isNotEmpty() }
    if (fromExec != null) return fromExec

    // Safe reflection fallback for read-only android.os.SystemProperties
    return runCatching {
      val cls = Class.forName("android.os.SystemProperties")
      val getMethod = cls.getMethod("get", String::class.java)
      (getMethod.invoke(null, key) as? String)?.trim()?.takeIf { it.isNotEmpty() }
    }.getOrNull()
  }

  fun runCommandSafely(command: List<String>, timeoutMs: Long = 1000L): String? {
    var process: Process? = null
    return try {
      process = ProcessBuilder(command)
        .redirectErrorStream(false)
        .start()
      val exited = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
      } else {
        true
      }
      if (!exited) {
        process.destroy()
        return null
      }
      val output = BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
        reader.readText().trim()
      }
      output.takeIf { it.isNotEmpty() }
    } catch (_: Throwable) {
      null
    } finally {
      runCatching { process?.destroy() }
    }
  }

  fun readProcFileLines(path: String, maxLines: Int = 2500): List<String> {
    val file = File(path)
    if (!file.exists() || !file.canRead()) return emptyList()
    return runCatching {
      file.bufferedReader().useLines { sequence ->
        sequence.take(maxLines).toList()
      }
    }.getOrDefault(emptyList())
  }

  fun detectEmulator(): Pair<Boolean, List<String>> {
    val hints = mutableListOf<String>()
    val fp = Build.FINGERPRINT.lowercase()
    val model = Build.MODEL.lowercase()
    val manufacturer = Build.MANUFACTURER.lowercase()
    val hardware = Build.HARDWARE.lowercase()
    val product = Build.PRODUCT.lowercase()
    val board = Build.BOARD.lowercase()
    val brand = Build.BRAND.lowercase()
    val device = Build.DEVICE.lowercase()

    if (fp.startsWith("generic") || fp.startsWith("unknown") || fp.contains("emulator") || fp.contains("sdk_gphone")) {
      hints += "fingerprint=${Build.FINGERPRINT}"
    }
    if (model.contains("google_sdk") || model.contains("emulator") || model.contains("android sdk built for")) {
      hints += "model=${Build.MODEL}"
    }
    if (manufacturer.contains("genymotion") || manufacturer.contains("unknown")) {
      hints += "manufacturer=${Build.MANUFACTURER}"
    }
    if (hardware.contains("goldfish") || hardware.contains("ranchu") || hardware.contains("vbox86")) {
      hints += "hardware=${Build.HARDWARE}"
    }
    if (product.contains("sdk") || product.contains("emulator") || product.contains("simulator") || product.contains("vbox86p")) {
      hints += "product=${Build.PRODUCT}"
    }
    if (board.contains("goldfish") || board.contains("ranchu")) {
      hints += "board=${Build.BOARD}"
    }
    if (brand.startsWith("generic") && device.startsWith("generic")) {
      hints += "brand/device=generic"
    }
    return Pair(hints.isNotEmpty(), hints)
  }
}
