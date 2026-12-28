package com.example.core.benchmark

import android.content.Context
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

data class BenchmarkResult(
  val timestampMillis: Long,
  val overallScore: Int,
  val tierLabel: String,
  val singleCoreOps: Int,
  val multiCoreOps: Int,
  val cpuCores: Int,
  val storageWriteMbPerSec: Double,
  val storageReadMbPerSec: Double,
  val memoryCopyMbPerSec: Double,
  val isNewPersonalBest: Boolean,
)

class PerformanceBenchmarkEngine(private val context: Context) {

  suspend fun runFullBenchmark(
    previousBest: Int,
    onProgress: (Float, String) -> Unit = { _, _ -> },
  ): BenchmarkResult = withContext(Dispatchers.Default) {
    // 1. Single-core SHA-256 + math workload
    onProgress(0.2f, "Testing single-core CPU speed…")
    val singleCoreOps = measureHashOps(durationMs = 450L)

    // 2. Multi-core parallel SHA-256 workload
    val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
    onProgress(0.45f, "Testing multi-core CPU ($cores threads)…")
    val multiCoreOps = coroutineScope {
      (0 until cores).map {
        async(Dispatchers.Default) { measureHashOps(durationMs = 450L) }
      }.awaitAll().sum()
    }

    // 3. Memory copy bandwidth
    onProgress(0.68f, "Measuring RAM copy bandwidth…")
    val memMbPerSec = measureMemoryBandwidthMbPerSec()

    // 4. Storage write & read speed (4 MB temp file in cacheDir, deleted immediately)
    onProgress(0.86f, "Benchmarking internal storage I/O…")
    val (writeSpeed, readSpeed) = withContext(Dispatchers.IO) { measureStorageSpeedMbPerSec() }

    val score = (
      (singleCoreOps / 12.0) +
        (multiCoreOps / 28.0) +
        (memMbPerSec * 0.12) +
        ((writeSpeed + readSpeed) * 0.8)
      ).toInt().coerceIn(50, 99999)

    val tier = when {
      score >= 6000 -> "Flagship Speed"
      score >= 3500 -> "High Performance"
      score >= 1800 -> "Balanced"
      else -> "Entry / Power Save"
    }

    onProgress(1f, "Benchmark finished!")
    BenchmarkResult(
      timestampMillis = System.currentTimeMillis(),
      overallScore = score,
      tierLabel = tier,
      singleCoreOps = singleCoreOps,
      multiCoreOps = multiCoreOps,
      cpuCores = cores,
      storageWriteMbPerSec = writeSpeed,
      storageReadMbPerSec = readSpeed,
      memoryCopyMbPerSec = memMbPerSec,
      isNewPersonalBest = score > previousBest,
    )
  }

  suspend fun measureGamingPingMs(): Int? = withContext(Dispatchers.IO) {
    runCatching {
      val start = System.nanoTime()
      val conn = (URL("https://www.google.com/generate_204").openConnection() as HttpURLConnection).apply {
        connectTimeout = 3000
        readTimeout = 3000
        requestMethod = "HEAD"
        useCaches = false
      }
      conn.connect()
      val code = conn.responseCode
      conn.disconnect()
      if (code in 200..399) ((System.nanoTime() - start) / 1_000_000L).toInt().coerceAtLeast(1) else null
    }.getOrNull()
  }

  private fun measureHashOps(durationMs: Long): Int {
    val md = MessageDigest.getInstance("SHA-256")
    val payload = ByteArray(1024) { (it * 31).toByte() }
    val endNs = System.nanoTime() + durationMs * 1_000_000L
    var count = 0
    while (System.nanoTime() < endNs) {
      md.update(payload)
      md.digest()
      count++
    }
    return count
  }

  private fun measureMemoryBandwidthMbPerSec(): Double {
    val sizeBytes = 4 * 1024 * 1024 // 4 MB
    val src = ByteArray(sizeBytes) { (it % 127).toByte() }
    val dst = ByteArray(sizeBytes)
    val iterations = 12
    val startNs = System.nanoTime()
    repeat(iterations) {
      System.arraycopy(src, 0, dst, 0, sizeBytes)
    }
    val elapsedSec = ((System.nanoTime() - startNs).coerceAtLeast(1L)) / 1_000_000_000.0
    val totalMb = (sizeBytes.toDouble() * iterations) / (1024.0 * 1024.0)
    return totalMb / elapsedSec
  }

  private fun measureStorageSpeedMbPerSec(): Pair<Double, Double> {
    val file = File(context.cacheDir, "dg_bench_tmp.bin")
    val chunk = ByteArray(64 * 1024) { (it * 7).toByte() }
    val totalChunks = 64 // 4 MB
    val totalMb = (chunk.size.toDouble() * totalChunks) / (1024.0 * 1024.0)
    return try {
      val wStart = System.nanoTime()
      FileOutputStream(file).use { fos ->
        repeat(totalChunks) { fos.write(chunk) }
        fos.fd.sync()
      }
      val wSec = ((System.nanoTime() - wStart).coerceAtLeast(1L)) / 1_000_000_000.0
      val writeMbPerSec = totalMb / wSec

      val rBuf = ByteArray(64 * 1024)
      val rStart = System.nanoTime()
      FileInputStream(file).use { fis ->
        while (fis.read(rBuf) > 0) {
          // read through
        }
      }
      val rSec = ((System.nanoTime() - rStart).coerceAtLeast(1L)) / 1_000_000_000.0
      val readMbPerSec = totalMb / rSec

      writeMbPerSec to readMbPerSec
    } catch (_: Exception) {
      0.0 to 0.0
    } finally {
      runCatching { file.delete() }
    }
  }
}
