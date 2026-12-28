package com.example.core.ai

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

object OfflineArtSynth {

  fun synthesizeImage(prompt: String, width: Int, height: Int): Bitmap {
    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val lower = prompt.lowercase(Locale.US)
    val seed = prompt.hashCode().toLong() xor 0x5DEECE66DL
    val rng = Random(seed)

    val (bg1, bg2, accent1, accent2) = pickPalette(lower, rng)

    // Render smooth pixel field for fractals / plasma / nebula styles
    val useFractal = "fractal" in lower || "mandelbrot" in lower || "julia" in lower || "galaxy" in lower
    if (useFractal) {
      renderJuliaField(bmp, width, height, bg1, accent1, accent2, rng)
    } else {
      val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
          width * 0.5f,
          height * 0.35f,
          maxOf(width, height) * 0.85f,
          intArrayOf(bg2, bg1),
          null,
          Shader.TileMode.CLAMP,
        )
      }
      canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)
    }

    // Add glowing cyber grid or wave layers
    if ("grid" in lower || "cyber" in lower || "futuristic" in lower || "matrix" in lower || !useFractal) {
      val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(48, Color.red(accent1), Color.green(accent1), Color.blue(accent1))
        strokeWidth = 2f
        style = Paint.Style.STROKE
      }
      val step = (minOf(width, height) / 14f).coerceAtLeast(24f)
      var x = 0f
      while (x <= width) {
        canvas.drawLine(x, 0f, x, height.toFloat(), gridPaint)
        x += step
      }
      var y = 0f
      while (y <= height) {
        canvas.drawLine(0f, y, width.toFloat(), y, gridPaint)
        y += step
      }
    }

    // Concentric glowing rings / energy waves
    val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeWidth = 4f
    }
    val cx = width * 0.5f
    val cy = height * 0.48f
    val maxR = minOf(width, height) * 0.42f
    for (i in 1..6) {
      val r = maxR * (i / 6f)
      val c = if (i % 2 == 0) accent1 else accent2
      ringPaint.color = Color.argb(140 - i * 15, Color.red(c), Color.green(c), Color.blue(c))
      canvas.drawCircle(cx, cy, r, ringPaint)
    }

    // Sine interference ribbons
    val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeWidth = 3f
      color = Color.argb(165, Color.red(accent2), Color.green(accent2), Color.blue(accent2))
    }
    val wavePath = Path()
    val amp = height * 0.08f
    val freq = 2.0 + rng.nextDouble() * 3.0
    val phase = rng.nextDouble() * PI * 2
    for (layer in 0..2) {
      wavePath.reset()
      val baseY = height * (0.35f + layer * 0.15f)
      for (px in 0..width step 8) {
        val t = px.toDouble() / width.toDouble()
        val py = baseY + (sin(t * PI * freq + phase + layer) * amp).toFloat()
        if (px == 0) wavePath.moveTo(px.toFloat(), py) else wavePath.lineTo(px.toFloat(), py)
      }
      canvas.drawPath(wavePath, wavePaint)
    }

    // Central Shield / Geometric Emblem when requested or by default
    if ("shield" in lower || "security" in lower || "emblem" in lower || "icon" in lower || "avatar" in lower) {
      val shieldPath = Path()
      val sw = minOf(width, height) * 0.24f
      val sh = minOf(width, height) * 0.29f
      shieldPath.moveTo(cx, cy - sh)
      shieldPath.lineTo(cx + sw, cy - sh * 0.45f)
      shieldPath.lineTo(cx + sw * 0.78f, cy + sh * 0.42f)
      shieldPath.lineTo(cx, cy + sh)
      shieldPath.lineTo(cx - sw * 0.78f, cy + sh * 0.42f)
      shieldPath.lineTo(cx - sw, cy - sh * 0.45f)
      shieldPath.close()

      val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(110, Color.red(accent1), Color.green(accent1), Color.blue(accent1))
      }
      val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 7f
        color = accent1
      }
      canvas.drawPath(shieldPath, fillPaint)
      canvas.drawPath(shieldPath, strokePaint)
    } else {
      // Luminous polygon constellation
      val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
      repeat(42) {
        val sx = rng.nextFloat() * width
        val sy = rng.nextFloat() * height
        val sr = 2f + rng.nextFloat() * 5f
        val c = if (rng.nextBoolean()) accent1 else accent2
        starPaint.color = Color.argb(170, Color.red(c), Color.green(c), Color.blue(c))
        canvas.drawCircle(sx, sy, sr, starPaint)
      }
    }

    return bmp
  }

  private fun renderJuliaField(
    bmp: Bitmap,
    width: Int,
    height: Int,
    bg: Int,
    c1: Int,
    c2: Int,
    rng: Random,
  ) {
    val cRe = -0.70176 + (rng.nextDouble() - 0.5) * 0.14
    val cIm = -0.3842 + (rng.nextDouble() - 0.5) * 0.14
    val maxIter = 28
    val step = 2 // 2x2 block rendering for fast sub-second generation on mobile
    val pixels = IntArray(width * height)
    for (y in 0 until height step step) {
      for (x in 0 until width step step) {
        var zr = 2.8 * (x - width * 0.5) / width
        var zi = 2.8 * (y - height * 0.5) / height
        var iter = 0
        while (zr * zr + zi * zi <= 4.0 && iter < maxIter) {
          val nr = zr * zr - zi * zi + cRe
          zi = 2.0 * zr * zi + cIm
          zr = nr
          iter++
        }
        val color = if (iter == maxIter) {
          bg
        } else {
          val t = iter.toFloat() / maxIter.toFloat()
          blend(c1, c2, t)
        }
        for (dy in 0 until step) {
          val yy = y + dy
          if (yy >= height) continue
          for (dx in 0 until step) {
            val xx = x + dx
            if (xx < width) pixels[yy * width + xx] = color
          }
        }
      }
    }
    bmp.setPixels(pixels, 0, width, 0, 0, width, height)
  }

  private fun blend(c1: Int, c2: Int, t: Float): Int {
    val clamped = t.coerceIn(0f, 1f)
    val r = (Color.red(c1) + (Color.red(c2) - Color.red(c1)) * clamped).toInt()
    val g = (Color.green(c1) + (Color.green(c2) - Color.green(c1)) * clamped).toInt()
    val b = (Color.blue(c1) + (Color.blue(c2) - Color.blue(c1)) * clamped).toInt()
    return Color.rgb(r, g, b)
  }

  private fun pickPalette(lower: String, rng: Random): List<Int> {
    return when {
      "red" in lower || "crimson" in lower || "fire" in lower ->
        listOf(Color.rgb(14, 6, 10), Color.rgb(48, 12, 22), Color.rgb(255, 77, 106), Color.rgb(255, 176, 32))
      "purple" in lower || "violet" in lower || "galaxy" in lower ->
        listOf(Color.rgb(12, 7, 24), Color.rgb(44, 18, 86), Color.rgb(168, 85, 247), Color.rgb(244, 114, 182))
      "blue" in lower || "ocean" in lower || "cyan" in lower ->
        listOf(Color.rgb(6, 14, 28), Color.rgb(12, 44, 82), Color.rgb(56, 189, 248), Color.rgb(20, 184, 166))
      "gold" in lower || "amber" in lower || "sun" in lower ->
        listOf(Color.rgb(18, 12, 6), Color.rgb(52, 34, 10), Color.rgb(255, 176, 32), Color.rgb(251, 113, 133))
      else -> {
        val hueShift = rng.nextInt(3)
        when (hueShift) {
          0 -> listOf(Color.rgb(8, 14, 20), Color.rgb(12, 44, 42), Color.rgb(0, 229, 155), Color.rgb(56, 189, 248))
          1 -> listOf(Color.rgb(10, 12, 24), Color.rgb(22, 36, 68), Color.rgb(56, 189, 248), Color.rgb(155, 107, 255))
          else -> listOf(Color.rgb(10, 16, 18), Color.rgb(20, 50, 38), Color.rgb(132, 204, 22), Color.rgb(20, 184, 166))
        }
      }
    }
  }
}
