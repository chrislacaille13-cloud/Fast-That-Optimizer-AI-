package com.example.ui.components

import android.view.Choreographer
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.OptimizerUiState
import com.example.ui.theme.LocalIntegrityColors

@Composable
fun BenchmarkAndFpsSection(
  optState: OptimizerUiState,
  bestScore: Int,
  onToggleFpsMeter: () -> Unit,
  onFpsSample: (Float, Float) -> Unit,
  onRunBenchmark: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalIntegrityColors.current

  // Real Choreographer FPS & Frame-time sampler (runs only when user enables meter)
  DisposableEffect(optState.fpsMeterActive) {
    if (!optState.fpsMeterActive) {
      return@DisposableEffect onDispose {}
    }
    var running = true
    var lastFrameNs = 0L
    var windowFrames = 0
    var windowStartNs = 0L
    val choreographer = Choreographer.getInstance()

    val callback = object : Choreographer.FrameCallback {
      override fun doFrame(frameTimeNanos: Long) {
        if (!running) return
        if (windowStartNs == 0L) {
          windowStartNs = frameTimeNanos
          lastFrameNs = frameTimeNanos
        } else {
          windowFrames++
          val elapsedNs = frameTimeNanos - windowStartNs
          if (elapsedNs >= 350_000_000L) { // ~3 updates per second for zero UI overhead
            val fps = (windowFrames * 1_000_000_000f) / elapsedNs.toFloat()
            val frameMs = 1000f / fps.coerceAtLeast(1f)
            onFpsSample(fps.coerceAtMost(240f), frameMs)
            windowStartNs = frameTimeNanos
            windowFrames = 0
          }
          lastFrameNs = frameTimeNanos
        }
        choreographer.postFrameCallback(this)
      }
    }
    choreographer.postFrameCallback(callback)
    onDispose {
      running = false
      choreographer.removeFrameCallback(callback)
    }
  }

  Column(
    verticalArrangement = Arrangement.spacedBy(12.dp),
    modifier = modifier.fillMaxWidth(),
  ) {
    // 1. Live FPS & Frame-Time Meter
    Surface(
      color = MaterialTheme.colorScheme.surfaceContainer,
      shape = MaterialTheme.shapes.large,
      border = BorderStroke(1.dp, if (optState.fpsMeterActive) palette.pass.copy(alpha = 0.45f) else palette.cardBorder),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
          Column(modifier = Modifier.weight(1f)) {
            Text("REAL-TIME FPS MONITOR", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            Text(
              text = if (optState.fpsMeterActive) "${"%.0f".format(optState.liveFps)} FPS  •  ${"%.1f".format(optState.liveFrameTimeMs)} ms/frame"
              else "Live Frame-Rate Meter",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = if (optState.fpsMeterActive) palette.pass else MaterialTheme.colorScheme.onBackground,
            )
          }
          GuardOutlinedButton(
            onClick = onToggleFpsMeter,
            modifier = Modifier.testTag("toggle_fps_meter_button"),
          ) {
            Icon(
              imageVector = if (optState.fpsMeterActive) Icons.Filled.Stop else Icons.Filled.PlayArrow,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            ButtonLabel(if (optState.fpsMeterActive) "Stop" else "Start")
          }
        }

        if (optState.fpsMeterActive && optState.fpsSamples.size >= 2) {
          val lineColor = palette.pass
          val gridColor = palette.cardBorder
          Canvas(
            modifier = Modifier
              .fillMaxWidth()
              .height(64.dp),
          ) {
            drawLine(gridColor, Offset(0f, size.height * 0.5f), Offset(size.width, size.height * 0.5f), strokeWidth = 1f)
            val samples = optState.fpsSamples
            val maxFps = maxOf(120f, samples.maxOrNull() ?: 60f)
            val stepX = size.width / (samples.size - 1).coerceAtLeast(1)
            val path = Path()
            samples.forEachIndexed { idx, value ->
              val x = idx * stepX
              val y = size.height - ((value / maxFps).coerceIn(0f, 1f) * (size.height - 8f) + 4f)
              if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, color = lineColor, style = Stroke(width = 4f, cap = StrokeCap.Round))
          }
        } else {
          Text(
            text = "Measures actual rendered frames using Android Choreographer to spot jank or confirm 60/90/120Hz smoothness.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    // 2. Real Hardware Speed Benchmark Lab
    Surface(
      color = MaterialTheme.colorScheme.surfaceContainer,
      shape = MaterialTheme.shapes.large,
      border = BorderStroke(1.dp, palette.cardBorder),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
          Icon(Icons.Filled.Speed, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text("SPEED BENCHMARK LAB", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            Text("CPU, RAM & Storage Test", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
          }
          if (bestScore > 0) {
            Surface(
              color = palette.warn.copy(alpha = 0.14f),
              shape = RoundedCornerShape(999.dp),
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = palette.warn, modifier = Modifier.size(13.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Best $bestScore", style = MaterialTheme.typography.labelSmall, color = palette.warn)
              }
            }
          }
        }

        if (optState.isBenchmarking) {
          LinearProgressIndicator(
            progress = { optState.benchmarkProgress },
            modifier = Modifier
              .fillMaxWidth()
              .height(6.dp)
              .clip(RoundedCornerShape(999.dp)),
          )
          Text(optState.benchmarkStatus, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }

        optState.lastBenchmark?.let { res ->
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, palette.pass.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text(
                  text = "Score: ${res.overallScore}",
                  style = MaterialTheme.typography.titleLarge,
                  fontWeight = FontWeight.Bold,
                  color = palette.pass,
                )
                Text(
                  text = if (res.isNewPersonalBest) "NEW BEST • ${res.tierLabel}" else res.tierLabel,
                  style = MaterialTheme.typography.labelSmall,
                  color = if (res.isNewPersonalBest) palette.warn else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                BenchMetricPill("Single-Core", "${res.singleCoreOps} ops", Modifier.weight(1f))
                BenchMetricPill("Multi (${res.cpuCores}c)", "${res.multiCoreOps} ops", Modifier.weight(1f))
              }
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                BenchMetricPill("RAM Copy", "${"%.0f".format(res.memoryCopyMbPerSec)} MB/s", Modifier.weight(1f))
                BenchMetricPill("Storage R/W", "${"%.0f".format(res.storageReadMbPerSec)}/${"%.0f".format(res.storageWriteMbPerSec)}", Modifier.weight(1f))
              }
            }
          }
        }

        GuardButton(
          onClick = onRunBenchmark,
          enabled = !optState.isBenchmarking,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("run_benchmark_button"),
        ) {
          if (optState.isBenchmarking) {
            CircularProgressIndicator(strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            ButtonLabel("Running Benchmark…")
          } else {
            Icon(Icons.Filled.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            ButtonLabel("Run Speed Benchmark (~2s)")
          }
        }
      }
    }
  }
}

@Composable
private fun BenchMetricPill(label: String, value: String, modifier: Modifier = Modifier) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    shape = MaterialTheme.shapes.small,
    modifier = modifier,
  ) {
    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
      Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Text(value, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
    }
  }
}
