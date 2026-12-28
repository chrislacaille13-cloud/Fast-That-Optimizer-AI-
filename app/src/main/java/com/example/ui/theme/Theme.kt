package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.example.data.ThemeMode

@Immutable
data class IntegrityColors(
  val pass: Color,
  val passContainer: Color,
  val onPassContainer: Color,
  val warn: Color,
  val warnContainer: Color,
  val onWarnContainer: Color,
  val fail: Color,
  val failContainer: Color,
  val onFailContainer: Color,
  val info: Color,
  val infoContainer: Color,
  val onInfoContainer: Color,
  val cardBorder: Color,
  val gaugeTrack: Color,
)

private val DarkIntegrityColors = IntegrityColors(
  pass = EmeraldPrimary,
  passContainer = EmeraldContainer,
  onPassContainer = EmeraldOnContainer,
  warn = AmberWarning,
  warnContainer = AmberContainer,
  onWarnContainer = AmberOnContainer,
  fail = CrimsonError,
  failContainer = CrimsonContainer,
  onFailContainer = CrimsonOnContainer,
  info = CyanSecondary,
  infoContainer = CyanContainer,
  onInfoContainer = CyanOnContainer,
  cardBorder = SlateOutlineSubtle,
  gaugeTrack = Color(0xFF1D2939),
)

private val LightIntegrityColors = IntegrityColors(
  pass = DeepEmerald,
  passContainer = DeepEmeraldContainer,
  onPassContainer = DeepEmeraldOnContainer,
  warn = DeepAmber,
  warnContainer = DeepAmberContainer,
  onWarnContainer = DeepAmberOnContainer,
  fail = DeepCrimson,
  failContainer = DeepCrimsonContainer,
  onFailContainer = DeepCrimsonOnContainer,
  info = DeepCyan,
  infoContainer = DeepCyanContainer,
  onInfoContainer = DeepCyanOnContainer,
  cardBorder = CrispOutlineSubtle,
  gaugeTrack = Color(0xFFD8E2EE),
)

val LocalIntegrityColors = staticCompositionLocalOf { DarkIntegrityColors }

/** Returns a WCAG-friendly high-contrast foreground color (dark ink or white) for any background swatch. */
fun contrastOnColor(bg: Color): Color =
  if (bg.luminance() > 0.42f) Color(0xFF0A0F16) else Color(0xFFFFFFFF)

private fun buildDarkScheme(customAccent: Color?) = run {
  val primary = customAccent?.let { base ->
    // Ensure very dark user colors stay readable on obsidian backgrounds
    if (base.luminance() < 0.08f) lerp(base, Color.White, 0.35f) else base
  } ?: EmeraldPrimary
  val onPrimary = if (customAccent != null) contrastOnColor(primary) else EmeraldOnPrimary
  val primaryContainer = if (customAccent != null) {
    lerp(ObsidianCanvas, primary, 0.24f)
  } else {
    EmeraldContainer
  }
  val onPrimaryContainer = if (customAccent != null) {
    lerp(primary, Color.White, 0.65f)
  } else {
    EmeraldOnContainer
  }

  darkColorScheme(
    primary = primary,
    onPrimary = onPrimary,
    primaryContainer = primaryContainer,
    onPrimaryContainer = onPrimaryContainer,
    secondary = CyanSecondary,
    onSecondary = CyanOnSecondary,
    secondaryContainer = CyanContainer,
    onSecondaryContainer = CyanOnContainer,
    tertiary = AmberWarning,
    onTertiary = Color(0xFF3E2600),
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = AmberOnContainer,
    background = ObsidianCanvas,
    onBackground = InkLight,
    surface = ObsidianCanvas,
    onSurface = InkLight,
    surfaceVariant = SlateSurfaceHigh,
    onSurfaceVariant = InkMuted,
    surfaceContainerLowest = ObsidianCanvas,
    surfaceContainerLow = SlateSurface,
    surfaceContainer = SlateSurface,
    surfaceContainerHigh = SlateSurfaceHigh,
    surfaceContainerHighest = SlateSurfaceHighest,
    outline = SlateOutline,
    outlineVariant = SlateOutlineSubtle,
    error = CrimsonError,
    onError = CrimsonOnError,
    errorContainer = CrimsonContainer,
    onErrorContainer = CrimsonOnContainer,
  )
}

private fun buildLightScheme(customAccent: Color?) = run {
  val primary = customAccent?.let { base ->
    // Ensure super bright user colors stay readable on light cards
    if (base.luminance() > 0.68f) lerp(base, Color.Black, 0.42f) else base
  } ?: DeepEmerald
  val onPrimary = if (customAccent != null) contrastOnColor(primary) else Color.White
  val primaryContainer = if (customAccent != null) {
    lerp(Color.White, primary, 0.18f)
  } else {
    DeepEmeraldContainer
  }
  val onPrimaryContainer = if (customAccent != null) {
    lerp(primary, Color.Black, 0.55f)
  } else {
    DeepEmeraldOnContainer
  }

  lightColorScheme(
    primary = primary,
    onPrimary = onPrimary,
    primaryContainer = primaryContainer,
    onPrimaryContainer = onPrimaryContainer,
    secondary = DeepCyan,
    onSecondary = Color.White,
    secondaryContainer = DeepCyanContainer,
    onSecondaryContainer = DeepCyanOnContainer,
    tertiary = DeepAmber,
    onTertiary = Color.White,
    tertiaryContainer = DeepAmberContainer,
    onTertiaryContainer = DeepAmberOnContainer,
    background = CloudCanvas,
    onBackground = InkDark,
    surface = CloudCanvas,
    onSurface = InkDark,
    surfaceVariant = CrispSurfaceHigh,
    onSurfaceVariant = InkSlate,
    surfaceContainerLowest = CrispSurface,
    surfaceContainerLow = CrispSurface,
    surfaceContainer = CrispSurface,
    surfaceContainerHigh = CrispSurfaceHigh,
    surfaceContainerHighest = CrispSurfaceHighest,
    outline = CrispOutline,
    outlineVariant = CrispOutlineSubtle,
    error = DeepCrimson,
    onError = Color.White,
    errorContainer = DeepCrimsonContainer,
    onErrorContainer = DeepCrimsonOnContainer,
  )
}

private val DeviceGuardShapes = Shapes(
  small = RoundedCornerShape(8.dp),
  medium = RoundedCornerShape(14.dp),
  large = RoundedCornerShape(20.dp),
  extraLarge = RoundedCornerShape(28.dp),
)

val AccentPresetSwatches: List<Pair<String, Color>> = listOf(
  "Emerald" to Color(0xFF00E59B),
  "Cyber Blue" to Color(0xFF38BDF8),
  "Electric Violet" to Color(0xFF9B6BFF),
  "Coral Red" to Color(0xFFFF5A70),
  "Amber Gold" to Color(0xFFFFB020),
  "Rose Magenta" to Color(0xFFEC4899),
  "Teal Mint" to Color(0xFF14B8A6),
  "Royal Indigo" to Color(0xFF6366F1),
  "Lime Pulse" to Color(0xFF84CC16),
  "Titanium" to Color(0xFF94A3B8),
)

@Composable
fun DeviceGuardTheme(
  themeMode: ThemeMode = ThemeMode.DARK,
  customAccentColor: Color? = null,
  content: @Composable () -> Unit,
) {
  val darkTheme = when (themeMode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.DARK -> true
    ThemeMode.LIGHT -> false
  }
  val colorScheme = if (darkTheme) {
    buildDarkScheme(customAccentColor)
  } else {
    buildLightScheme(customAccentColor)
  }
  val integrityColors = if (darkTheme) DarkIntegrityColors else LightIntegrityColors

  CompositionLocalProvider(LocalIntegrityColors provides integrityColors) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = DeviceGuardTypography,
      shapes = DeviceGuardShapes,
      content = content,
    )
  }
}
