package com.example.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.data.BackgroundStyle
import com.example.data.CardBorderStyle
import com.example.data.CornerRadiusStyle
import com.example.data.FontScalePreset
import com.example.data.ThemeMode
import com.example.data.UserSettings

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

@Immutable
data class ThemeAtmosphere(
  val baseBackground: Color = ObsidianCanvas,
  val gradientEnd: Color = SlateSurfaceHigh,
  val accent: Color = EmeraldPrimary,
  val secondary: Color = CyanSecondary,
  val backgroundStyle: BackgroundStyle = BackgroundStyle.RADIAL_GLOW,
  val isDark: Boolean = true,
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
val LocalThemeAtmosphere = staticCompositionLocalOf { ThemeAtmosphere() }

fun contrastOnColor(bg: Color): Color =
  if (bg.luminance() > 0.42f) Color(0xFF0A0F16) else Color(0xFFFFFFFF)

data class FullThemePreset(
  val id: String,
  val name: String,
  val subtitle: String,
  val mode: ThemeMode,
  val accent: Color,
  val secondary: Color,
  val background: Color,
  val surface: Color,
  val gradientEnd: Color,
  val backgroundStyle: BackgroundStyle,
  val cornerStyle: CornerRadiusStyle,
  val borderStyle: CardBorderStyle,
)

val CuratedThemePresets: List<FullThemePreset> = listOf(
  FullThemePreset(
    id = "obsidian_emerald",
    name = "Obsidian Emerald",
    subtitle = "Precision dark slate & neon mint",
    mode = ThemeMode.DARK,
    accent = Color(0xFF00E59B),
    secondary = Color(0xFF38BDF8),
    background = ObsidianCanvas,
    surface = SlateSurface,
    gradientEnd = Color(0xFF132436),
    backgroundStyle = BackgroundStyle.RADIAL_GLOW,
    cornerStyle = CornerRadiusStyle.BALANCED,
    borderStyle = CardBorderStyle.SUBTLE,
  ),
  FullThemePreset(
    id = "midnight_cyber",
    name = "Midnight Cyber",
    subtitle = "Deep navy grid & electric cyan",
    mode = ThemeMode.DARK,
    accent = Color(0xFF38BDF8),
    secondary = Color(0xFF818CF8),
    background = Color(0xFF060B18),
    surface = Color(0xFF0E172E),
    gradientEnd = Color(0xFF172554),
    backgroundStyle = BackgroundStyle.CYBER_GRID,
    cornerStyle = CornerRadiusStyle.SHARP,
    borderStyle = CardBorderStyle.ACCENT_GLOW,
  ),
  FullThemePreset(
    id = "amoled_neon",
    name = "AMOLED Matrix",
    subtitle = "True 0x000000 black & neon lime",
    mode = ThemeMode.AMOLED,
    accent = Color(0xFF22C55E),
    secondary = Color(0xFF14B8A6),
    background = Color(0xFF000000),
    surface = Color(0xFF0A0F0D),
    gradientEnd = Color(0xFF052E16),
    backgroundStyle = BackgroundStyle.SOLID,
    cornerStyle = CornerRadiusStyle.SHARP,
    borderStyle = CardBorderStyle.CRISP,
  ),
  FullThemePreset(
    id = "royal_aurora",
    name = "Royal Aurora",
    subtitle = "Plum cosmos, violet glow & pink",
    mode = ThemeMode.DARK,
    accent = Color(0xFFA855F7),
    secondary = Color(0xFFF472B6),
    background = Color(0xFF0F091A),
    surface = Color(0xFF1A112B),
    gradientEnd = Color(0xFF2E1065),
    backgroundStyle = BackgroundStyle.AURORA_MESH,
    cornerStyle = CornerRadiusStyle.ROUNDED,
    borderStyle = CardBorderStyle.ACCENT_GLOW,
  ),
  FullThemePreset(
    id = "crimson_ops",
    name = "Crimson Ops",
    subtitle = "Carbon stealth & tactical red",
    mode = ThemeMode.DARK,
    accent = Color(0xFFFF4D6A),
    secondary = Color(0xFFFFB020),
    background = Color(0xFF110A0E),
    surface = Color(0xFF1D1218),
    gradientEnd = Color(0xFF3B0D1B),
    backgroundStyle = BackgroundStyle.DUAL_GRADIENT,
    cornerStyle = CornerRadiusStyle.BALANCED,
    borderStyle = CardBorderStyle.CRISP,
  ),
  FullThemePreset(
    id = "solar_amber",
    name = "Solarized Amber",
    subtitle = "Warm espresso & golden amber",
    mode = ThemeMode.DARK,
    accent = Color(0xFFFFB020),
    secondary = Color(0xFFFB7185),
    background = Color(0xFF130F09),
    surface = Color(0xFF1F1910),
    gradientEnd = Color(0xFF3B280A),
    backgroundStyle = BackgroundStyle.RADIAL_GLOW,
    cornerStyle = CornerRadiusStyle.ROUNDED,
    borderStyle = CardBorderStyle.SUBTLE,
  ),
  FullThemePreset(
    id = "arctic_daylight",
    name = "Arctic Ice",
    subtitle = "Clean frosty light with cobalt",
    mode = ThemeMode.LIGHT,
    accent = Color(0xFF0284C7),
    secondary = Color(0xFF0D9488),
    background = Color(0xFFF0F7FF),
    surface = Color(0xFFFFFFFF),
    gradientEnd = Color(0xFFDBEAFE),
    backgroundStyle = BackgroundStyle.DUAL_GRADIENT,
    cornerStyle = CornerRadiusStyle.ROUNDED,
    borderStyle = CardBorderStyle.SUBTLE,
  ),
  FullThemePreset(
    id = "paper_studio",
    name = "Warm Paper",
    subtitle = "Minimal daylight stone & indigo",
    mode = ThemeMode.LIGHT,
    accent = Color(0xFF4F46E5),
    secondary = Color(0xFFE11D48),
    background = Color(0xFFF8F6F2),
    surface = Color(0xFFFFFFFF),
    gradientEnd = Color(0xFFEDE9FE),
    backgroundStyle = BackgroundStyle.SOLID,
    cornerStyle = CornerRadiusStyle.PILL,
    borderStyle = CardBorderStyle.CRISP,
  ),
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

val BackgroundPresetSwatches: List<Pair<String, Color>> = listOf(
  "Obsidian" to ObsidianCanvas,
  "Pure Black" to Color(0xFF000000),
  "Deep Navy" to Color(0xFF060B18),
  "Midnight Plum" to Color(0xFF0F091A),
  "Forest Night" to Color(0xFF07130E),
  "Carbon Red" to Color(0xFF120A0E),
  "Warm Slate" to Color(0xFF141312),
  "Cloud Light" to CloudCanvas,
  "Arctic Ice" to Color(0xFFF0F7FF),
  "Warm Paper" to Color(0xFFF8F6F2),
)

private fun buildDarkScheme(
  isAmoled: Boolean,
  customAccent: Color?,
  customSecondary: Color?,
  customBackground: Color?,
  customSurface: Color?,
  surfaceOpacity: Float,
) = run {
  val baseBg = customBackground ?: if (isAmoled) Color(0xFF000000) else ObsidianCanvas
  val baseSurf = customSurface ?: if (isAmoled) Color(0xFF0A0D12) else SlateSurface
  val isBgActuallyLight = baseBg.luminance() > 0.5f
  val onBg = if (isBgActuallyLight) InkDark else InkLight
  val onSurf = if (baseSurf.luminance() > 0.5f) InkDark else InkLight
  val onSurfVar = if (baseSurf.luminance() > 0.5f) InkSlate else InkMuted

  val primary = customAccent?.let { base ->
    if (!isBgActuallyLight && base.luminance() < 0.08f) lerp(base, Color.White, 0.35f) else base
  } ?: EmeraldPrimary
  val onPrimary = if (customAccent != null) contrastOnColor(primary) else EmeraldOnPrimary
  val primaryContainer = lerp(baseSurf, primary, 0.24f)
  val onPrimaryContainer = if (baseSurf.luminance() > 0.5f) lerp(primary, Color.Black, 0.55f) else lerp(primary, Color.White, 0.65f)

  val secondary = customSecondary ?: CyanSecondary
  val onSecondary = contrastOnColor(secondary)
  val secondaryContainer = lerp(baseSurf, secondary, 0.22f)
  val onSecondaryContainer = lerp(secondary, if (isBgActuallyLight) Color.Black else Color.White, 0.65f)

  val surfWithAlpha = baseSurf.copy(alpha = surfaceOpacity.coerceIn(0.65f, 1.0f))
  val surfHigh = lerp(baseSurf, if (isBgActuallyLight) Color.Black else Color.White, 0.06f)
    .copy(alpha = surfaceOpacity.coerceIn(0.65f, 1.0f))
  val surfHighest = lerp(baseSurf, if (isBgActuallyLight) Color.Black else Color.White, 0.12f)
    .copy(alpha = surfaceOpacity.coerceIn(0.65f, 1.0f))
  val surfLow = lerp(baseBg, baseSurf, 0.72f).copy(alpha = surfaceOpacity.coerceIn(0.65f, 1.0f))

  darkColorScheme(
    primary = primary,
    onPrimary = onPrimary,
    primaryContainer = primaryContainer,
    onPrimaryContainer = onPrimaryContainer,
    secondary = secondary,
    onSecondary = onSecondary,
    secondaryContainer = secondaryContainer,
    onSecondaryContainer = onSecondaryContainer,
    tertiary = AmberWarning,
    onTertiary = Color(0xFF3E2600),
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = AmberOnContainer,
    background = baseBg,
    onBackground = onBg,
    surface = baseBg,
    onSurface = onSurf,
    surfaceVariant = surfHigh,
    onSurfaceVariant = onSurfVar,
    surfaceContainerLowest = baseBg,
    surfaceContainerLow = surfLow,
    surfaceContainer = surfWithAlpha,
    surfaceContainerHigh = surfHigh,
    surfaceContainerHighest = surfHighest,
    outline = lerp(baseSurf, onSurf, 0.25f),
    outlineVariant = lerp(baseSurf, onSurf, 0.14f),
    error = CrimsonError,
    onError = CrimsonOnError,
    errorContainer = CrimsonContainer,
    onErrorContainer = CrimsonOnContainer,
  )
}

private fun buildLightScheme(
  customAccent: Color?,
  customSecondary: Color?,
  customBackground: Color?,
  customSurface: Color?,
  surfaceOpacity: Float,
) = run {
  val baseBg = customBackground ?: CloudCanvas
  val baseSurf = customSurface ?: CrispSurface
  val isBgActuallyDark = baseBg.luminance() < 0.28f
  val onBg = if (isBgActuallyDark) InkLight else InkDark
  val onSurf = if (baseSurf.luminance() < 0.28f) InkLight else InkDark
  val onSurfVar = if (baseSurf.luminance() < 0.28f) InkMuted else InkSlate

  val primary = customAccent?.let { base ->
    if (!isBgActuallyDark && base.luminance() > 0.68f) lerp(base, Color.Black, 0.42f) else base
  } ?: DeepEmerald
  val onPrimary = contrastOnColor(primary)
  val primaryContainer = lerp(baseSurf, primary, 0.18f)
  val onPrimaryContainer = if (baseSurf.luminance() < 0.28f) lerp(primary, Color.White, 0.65f) else lerp(primary, Color.Black, 0.55f)

  val secondary = customSecondary ?: DeepCyan
  val onSecondary = contrastOnColor(secondary)
  val secondaryContainer = lerp(baseSurf, secondary, 0.18f)
  val onSecondaryContainer = lerp(secondary, if (isBgActuallyDark) Color.White else Color.Black, 0.55f)

  val surfWithAlpha = baseSurf.copy(alpha = surfaceOpacity.coerceIn(0.65f, 1.0f))
  val surfHigh = lerp(baseSurf, if (isBgActuallyDark) Color.White else Color(0xFF0F172A), 0.06f)
    .copy(alpha = surfaceOpacity.coerceIn(0.65f, 1.0f))
  val surfHighest = lerp(baseSurf, if (isBgActuallyDark) Color.White else Color(0xFF0F172A), 0.11f)
    .copy(alpha = surfaceOpacity.coerceIn(0.65f, 1.0f))
  val surfLow = lerp(baseBg, baseSurf, 0.85f).copy(alpha = surfaceOpacity.coerceIn(0.65f, 1.0f))

  lightColorScheme(
    primary = primary,
    onPrimary = onPrimary,
    primaryContainer = primaryContainer,
    onPrimaryContainer = onPrimaryContainer,
    secondary = secondary,
    onSecondary = onSecondary,
    secondaryContainer = secondaryContainer,
    onSecondaryContainer = onSecondaryContainer,
    tertiary = DeepAmber,
    onTertiary = Color.White,
    tertiaryContainer = DeepAmberContainer,
    onTertiaryContainer = DeepAmberOnContainer,
    background = baseBg,
    onBackground = onBg,
    surface = baseBg,
    onSurface = onSurf,
    surfaceVariant = surfHigh,
    onSurfaceVariant = onSurfVar,
    surfaceContainerLowest = baseSurf,
    surfaceContainerLow = surfLow,
    surfaceContainer = surfWithAlpha,
    surfaceContainerHigh = surfHigh,
    surfaceContainerHighest = surfHighest,
    outline = lerp(baseSurf, onSurf, 0.25f),
    outlineVariant = lerp(baseSurf, onSurf, 0.12f),
    error = DeepCrimson,
    onError = Color.White,
    errorContainer = DeepCrimsonContainer,
    onErrorContainer = DeepCrimsonOnContainer,
  )
}

private fun buildDynamicShapes(cornerStyle: CornerRadiusStyle): Shapes = Shapes(
  small = RoundedCornerShape((cornerStyle.mediumDp / 2).coerceAtLeast(4).dp),
  medium = RoundedCornerShape(cornerStyle.mediumDp.dp),
  large = RoundedCornerShape(cornerStyle.largeDp.dp),
  extraLarge = RoundedCornerShape(cornerStyle.extraLargeDp.dp),
)

private fun buildDynamicTypography(scale: Float, monoHeaders: Boolean): Typography {
  val base = DeviceGuardTypography
  val headerFont = if (monoHeaders) JetBrainsMonoFamily else SpaceGroteskFamily
  return base.copy(
    displayLarge = base.displayLarge.copy(fontSize = base.displayLarge.fontSize * scale, lineHeight = base.displayLarge.lineHeight * scale, fontFamily = headerFont),
    displayMedium = base.displayMedium.copy(fontSize = base.displayMedium.fontSize * scale, lineHeight = base.displayMedium.lineHeight * scale, fontFamily = headerFont),
    headlineMedium = base.headlineMedium.copy(fontSize = base.headlineMedium.fontSize * scale, lineHeight = base.headlineMedium.lineHeight * scale, fontFamily = headerFont),
    headlineSmall = base.headlineSmall.copy(fontSize = base.headlineSmall.fontSize * scale, lineHeight = base.headlineSmall.lineHeight * scale, fontFamily = headerFont),
    titleLarge = base.titleLarge.copy(fontSize = base.titleLarge.fontSize * scale, lineHeight = base.titleLarge.lineHeight * scale, fontFamily = headerFont),
    titleMedium = base.titleMedium.copy(fontSize = base.titleMedium.fontSize * scale, lineHeight = base.titleMedium.lineHeight * scale),
    titleSmall = base.titleSmall.copy(fontSize = base.titleSmall.fontSize * scale, lineHeight = base.titleSmall.lineHeight * scale),
    bodyLarge = base.bodyLarge.copy(fontSize = base.bodyLarge.fontSize * scale, lineHeight = base.bodyLarge.lineHeight * scale),
    bodyMedium = base.bodyMedium.copy(fontSize = base.bodyMedium.fontSize * scale, lineHeight = base.bodyMedium.lineHeight * scale),
    bodySmall = base.bodySmall.copy(fontSize = base.bodySmall.fontSize * scale, lineHeight = base.bodySmall.lineHeight * scale),
    labelLarge = base.labelLarge.copy(fontSize = base.labelLarge.fontSize * scale, lineHeight = base.labelLarge.lineHeight * scale),
    labelMedium = base.labelMedium.copy(fontSize = base.labelMedium.fontSize * scale, lineHeight = base.labelMedium.lineHeight * scale),
    labelSmall = base.labelSmall.copy(fontSize = base.labelSmall.fontSize * scale, lineHeight = base.labelSmall.lineHeight * scale),
  )
}

@Composable
fun DeviceGuardTheme(
  settings: UserSettings = UserSettings(),
  content: @Composable () -> Unit,
) {
  val darkTheme = when (settings.themeMode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.DARK, ThemeMode.AMOLED -> true
    ThemeMode.LIGHT -> false
  }
  val isAmoled = settings.themeMode == ThemeMode.AMOLED

  val customAccent = settings.customAccentArgb?.let { Color(it.toInt()) }
  val customSecondary = settings.customSecondaryArgb?.let { Color(it.toInt()) }
  val customBackground = settings.customBackgroundArgb?.let { Color(it.toInt()) }
  val customSurface = settings.customSurfaceArgb?.let { Color(it.toInt()) }
  val customGradientEnd = settings.customGradientEndArgb?.let { Color(it.toInt()) }

  val colorScheme = if (darkTheme) {
    buildDarkScheme(
      isAmoled = isAmoled,
      customAccent = customAccent,
      customSecondary = customSecondary,
      customBackground = customBackground,
      customSurface = customSurface,
      surfaceOpacity = settings.surfaceOpacity,
    )
  } else {
    buildLightScheme(
      customAccent = customAccent,
      customSecondary = customSecondary,
      customBackground = customBackground,
      customSurface = customSurface,
      surfaceOpacity = settings.surfaceOpacity,
    )
  }

  val baseIntegrity = if (darkTheme) DarkIntegrityColors else LightIntegrityColors
  val borderColor = when (settings.cardBorderStyle) {
    CardBorderStyle.SUBTLE -> colorScheme.outlineVariant
    CardBorderStyle.CRISP -> colorScheme.outline
    CardBorderStyle.ACCENT_GLOW -> colorScheme.primary.copy(alpha = 0.55f)
    CardBorderStyle.BORDERLESS -> Color.Transparent
  }
  val integrityColors = baseIntegrity.copy(
    cardBorder = borderColor,
    info = colorScheme.secondary,
  )

  val atmosphere = ThemeAtmosphere(
    baseBackground = colorScheme.background,
    gradientEnd = customGradientEnd ?: lerp(colorScheme.background, colorScheme.primary, if (darkTheme) 0.16f else 0.10f),
    accent = colorScheme.primary,
    secondary = colorScheme.secondary,
    backgroundStyle = settings.backgroundStyle,
    isDark = darkTheme,
  )

  val dynamicShapes = buildDynamicShapes(settings.cornerRadiusStyle)
  val dynamicTypography = buildDynamicTypography(
    scale = settings.fontScalePreset.scale,
    monoHeaders = settings.useMonospaceHeaders,
  )

  val currentDensity = LocalDensity.current
  val uiScale = settings.uiScale.coerceIn(0.75f, 1.30f)
  val scaledDensity = Density(
    density = currentDensity.density * uiScale,
    fontScale = currentDensity.fontScale * uiScale,
  )

  CompositionLocalProvider(
    LocalDensity provides scaledDensity,
    LocalIntegrityColors provides integrityColors,
    LocalThemeAtmosphere provides atmosphere,
  ) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = dynamicTypography,
      shapes = dynamicShapes,
      content = content,
    )
  }
}

@Composable
fun ThemedAppBackdrop(
  modifier: Modifier = Modifier,
) {
  val atmo = LocalThemeAtmosphere.current
  val baseBg = atmo.baseBackground
  val accent = atmo.accent
  val secondary = atmo.secondary
  val gradEnd = atmo.gradientEnd

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(baseBg),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      when (atmo.backgroundStyle) {
        BackgroundStyle.SOLID -> Unit
        BackgroundStyle.RADIAL_GLOW -> {
          drawCircle(
            brush = Brush.radialGradient(
              colors = listOf(accent.copy(alpha = if (atmo.isDark) 0.14f else 0.12f), Color.Transparent),
              center = Offset(size.width * 0.5f, size.height * 0.15f),
              radius = size.minDimension * 0.9f,
            ),
            center = Offset(size.width * 0.5f, size.height * 0.15f),
            radius = size.minDimension * 0.9f,
          )
        }
        BackgroundStyle.DUAL_GRADIENT -> {
          drawRect(
            brush = Brush.linearGradient(
              colors = listOf(baseBg, gradEnd),
              start = Offset.Zero,
              end = Offset(size.width, size.height),
            ),
          )
        }
        BackgroundStyle.CYBER_GRID -> {
          drawRect(
            brush = Brush.verticalGradient(listOf(baseBg, gradEnd)),
          )
          val step = 32.dp.toPx()
          val lineColor = accent.copy(alpha = if (atmo.isDark) 0.08f else 0.07f)
          var x = 0f
          while (x <= size.width) {
            drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
            x += step
          }
          var y = 0f
          while (y <= size.height) {
            drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            y += step
          }
        }
        BackgroundStyle.AURORA_MESH -> {
          drawRect(baseBg)
          drawCircle(
            brush = Brush.radialGradient(
              colors = listOf(accent.copy(alpha = if (atmo.isDark) 0.22f else 0.16f), Color.Transparent),
              center = Offset(size.width * 0.15f, size.height * 0.18f),
              radius = size.minDimension * 0.75f,
            ),
            center = Offset(size.width * 0.15f, size.height * 0.18f),
            radius = size.minDimension * 0.75f,
          )
          drawCircle(
            brush = Brush.radialGradient(
              colors = listOf(secondary.copy(alpha = if (atmo.isDark) 0.20f else 0.14f), Color.Transparent),
              center = Offset(size.width * 0.85f, size.height * 0.78f),
              radius = size.minDimension * 0.80f,
            ),
            center = Offset(size.width * 0.85f, size.height * 0.78f),
            radius = size.minDimension * 0.80f,
          )
        }
      }
    }
  }
}

fun Color.toArgbLong(): Long = this.toArgb().toLong() and 0xFFFFFFFFL
