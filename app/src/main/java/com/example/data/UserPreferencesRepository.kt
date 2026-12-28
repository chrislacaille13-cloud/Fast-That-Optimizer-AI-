package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.backup.CloudSecretVault
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.deviceGuardPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
  name = "deviceguard_settings",
)

enum class ThemeMode(val label: String) {
  SYSTEM("System"),
  DARK("Dark"),
  LIGHT("Light"),
  AMOLED("AMOLED"),
}

enum class BackgroundStyle(val label: String) {
  SOLID("Solid"),
  RADIAL_GLOW("Radial Glow"),
  DUAL_GRADIENT("Dual Gradient"),
  CYBER_GRID("Cyber Grid"),
  AURORA_MESH("Aurora Mesh"),
}

enum class CornerRadiusStyle(val label: String, val mediumDp: Int, val largeDp: Int, val extraLargeDp: Int) {
  SHARP("Sharp", 6, 8, 12),
  BALANCED("Balanced", 14, 20, 28),
  ROUNDED("Rounded", 20, 26, 32),
  PILL("Soft Pill", 24, 30, 36),
}

enum class CardBorderStyle(val label: String) {
  SUBTLE("Subtle"),
  CRISP("Crisp"),
  ACCENT_GLOW("Accent Edge"),
  BORDERLESS("Minimal"),
}

enum class FontScalePreset(val label: String, val scale: Float) {
  COMPACT("Compact", 0.92f),
  STANDARD("Standard", 1.0f),
  LARGE("Comfort+", 1.08f),
}

enum class ScanDepth(val label: String, val description: String) {
  STANDARD("Standard", "Fast 14-probe root, system & keystore audit"),
  DEEP("Deep", "Full 24-probe audit including encryption, VPN, biometrics & thermal"),
}

enum class PerformanceMode(val label: String, val subtitle: String) {
  BATTERY_EXTREME(
    label = "Eco Max",
    subtitle = "Locks 60Hz refresh cap, suppresses heavy glows & animations, disables sustained boost, and trims memory buffers for maximum battery life",
  ),
  STANDARD(
    label = "Balanced",
    subtitle = "Adaptive display refresh rate, standard Material 3 animations, and balanced CPU/GPU thermal behavior",
  ),
  FAST_HOME(
    label = "Turbo UI",
    subtitle = "Strips decorative Canvas glows and transition overhead while preserving high refresh smoothness for ultra-snappy navigation",
  ),
  GAMING(
    label = "Esports Pro",
    subtitle = "Unlocks max supported display Hz (90–144Hz), activates Android Sustained Performance Mode (API 24+), prevents dimming, and guards thermals",
  ),
}

enum class CloudProviderMode(val label: String, val subtitle: String) {
  NONE("Local Only", "Store backups only on your phone as verified ZIP archives"),
  GITHUB_GIST("GitHub Gist", "Sync to a private Gist in your GitHub account via Personal Access Token"),
  GITHUB_REPO("GitHub Repo", "Commit versioned backup JSON directly to a private GitHub repository"),
  WEBDAV("WebDAV", "Sync to Nextcloud, OwnCloud, Synology, or any HTTPS WebDAV server"),
  SUPABASE("Supabase", "Sync to your own Supabase table via PostgREST HTTPS API"),
  CUSTOM_REST("Custom HTTPS", "Push/pull backup JSON via your own REST endpoint or S3 presigned URL"),
}

data class UserSettings(
  val themeMode: ThemeMode = ThemeMode.DARK,
  val customAccentArgb: Long? = null,
  val customSecondaryArgb: Long? = null,
  val customBackgroundArgb: Long? = null,
  val customSurfaceArgb: Long? = null,
  val customGradientEndArgb: Long? = null,
  val backgroundStyle: BackgroundStyle = BackgroundStyle.RADIAL_GLOW,
  val cornerRadiusStyle: CornerRadiusStyle = CornerRadiusStyle.BALANCED,
  val cardBorderStyle: CardBorderStyle = CardBorderStyle.SUBTLE,
  val surfaceOpacity: Float = 1.0f,
  val fontScalePreset: FontScalePreset = FontScalePreset.STANDARD,
  val uiScale: Float = 1.0f,
  val useMonospaceHeaders: Boolean = false,
  val offlineMode: Boolean = false,
  val autoScanOnLaunch: Boolean = true,
  val scanDepth: ScanDepth = ScanDepth.DEEP,
  val autoRescanPrompt: Boolean = true,
  val includeSpecsInReport: Boolean = true,
  val historyRetentionLimit: Int = 50,
  val performanceMode: PerformanceMode = PerformanceMode.STANDARD,
  val preferMaxRefreshRate: Boolean = false,
  val targetRefreshRateCapHz: Int = 0, // 0 = Auto Max, or 60, 90, 120, 144
  val sustainedPerformanceMode: Boolean = false,
  val reduceMotionEffects: Boolean = false,
  val trimMemoryOnOptimize: Boolean = true,
  val autoThermalGuard: Boolean = true,
  val keepScreenAwakeInGaming: Boolean = true,
  val bestBenchmarkScore: Int = 0,
  val lastOptimizedAtMillis: Long = 0L,
  val lastOptimizerProfile: String = "",
  val hasCompletedOnboarding: Boolean = false,
  // Optional Online AI boost — strictly OFF by default so app & GitHub APK work 100% offline/key-free
  val onlineAiEnabled: Boolean = false,
  val onlineAiApiKey: String = "",
  val onlineAiModel: String = "gemini-2.5-flash",
  // Optional User-Owned Cloud Sync (GitHub Gist/Repo, WebDAV, Supabase, Custom HTTPS)
  val cloudProviderMode: CloudProviderMode = CloudProviderMode.NONE,
  val githubToken: String = "",
  val githubGistId: String = "",
  val githubRepoOwnerSlashName: String = "",
  val githubRepoBranch: String = "main",
  val githubRepoPath: String = "backups/deviceguard_cloud_backup.json",
  val customCloudUrl: String = "",
  val customCloudUsername: String = "",
  val customCloudSecret: String = "",
  val customCloudSlotOrHeader: String = "primary",
  val lastCloudSyncAtMillis: Long = 0L,
  val lastCloudSyncSummary: String = "",
) {
  val isFastHomeActive: Boolean
    get() = reduceMotionEffects ||
      performanceMode == PerformanceMode.FAST_HOME ||
      performanceMode == PerformanceMode.GAMING ||
      performanceMode == PerformanceMode.BATTERY_EXTREME

  val hasAnyCustomTheme: Boolean
    get() = customAccentArgb != null ||
      customSecondaryArgb != null ||
      customBackgroundArgb != null ||
      customSurfaceArgb != null ||
      customGradientEndArgb != null ||
      backgroundStyle != BackgroundStyle.RADIAL_GLOW ||
      cornerRadiusStyle != CornerRadiusStyle.BALANCED ||
      cardBorderStyle != CardBorderStyle.SUBTLE ||
      surfaceOpacity < 0.99f ||
      fontScalePreset != FontScalePreset.STANDARD ||
      useMonospaceHeaders
}

class UserPreferencesRepository(private val context: Context) {

  private object Keys {
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val CUSTOM_ACCENT_ARGB = longPreferencesKey("custom_accent_argb")
    val HAS_CUSTOM_ACCENT = booleanPreferencesKey("has_custom_accent")
    val CUSTOM_SECONDARY_ARGB = longPreferencesKey("custom_secondary_argb")
    val CUSTOM_BACKGROUND_ARGB = longPreferencesKey("custom_background_argb")
    val CUSTOM_SURFACE_ARGB = longPreferencesKey("custom_surface_argb")
    val CUSTOM_GRADIENT_END_ARGB = longPreferencesKey("custom_gradient_end_argb")
    val BACKGROUND_STYLE = stringPreferencesKey("background_style")
    val CORNER_RADIUS_STYLE = stringPreferencesKey("corner_radius_style")
    val CARD_BORDER_STYLE = stringPreferencesKey("card_border_style")
    val SURFACE_OPACITY = floatPreferencesKey("surface_opacity")
    val FONT_SCALE_PRESET = stringPreferencesKey("font_scale_preset")
    val UI_SCALE = floatPreferencesKey("ui_scale")
    val USE_MONOSPACE_HEADERS = booleanPreferencesKey("use_monospace_headers")
    val OFFLINE_MODE = booleanPreferencesKey("offline_mode")
    val AUTO_SCAN_ON_LAUNCH = booleanPreferencesKey("auto_scan_on_launch")
    val SCAN_DEPTH = stringPreferencesKey("scan_depth")
    val AUTO_RESCAN_PROMPT = booleanPreferencesKey("auto_rescan_prompt")
    val INCLUDE_SPECS_IN_REPORT = booleanPreferencesKey("include_specs_in_report")
    val HISTORY_RETENTION_LIMIT = intPreferencesKey("history_retention_limit")
    val PERFORMANCE_MODE = stringPreferencesKey("performance_mode")
    val PREFER_MAX_REFRESH = booleanPreferencesKey("prefer_max_refresh_rate")
    val TARGET_REFRESH_CAP_HZ = intPreferencesKey("target_refresh_rate_cap_hz")
    val SUSTAINED_PERFORMANCE_MODE = booleanPreferencesKey("sustained_performance_mode")
    val REDUCE_MOTION_EFFECTS = booleanPreferencesKey("reduce_motion_effects")
    val TRIM_MEMORY_ON_OPTIMIZE = booleanPreferencesKey("trim_memory_on_optimize")
    val AUTO_THERMAL_GUARD = booleanPreferencesKey("auto_thermal_guard")
    val KEEP_SCREEN_AWAKE_GAMING = booleanPreferencesKey("keep_screen_awake_gaming")
    val BEST_BENCHMARK_SCORE = intPreferencesKey("best_benchmark_score")
    val LAST_OPTIMIZED_AT = longPreferencesKey("last_optimized_at")
    val LAST_OPTIMIZER_PROFILE = stringPreferencesKey("last_optimizer_profile")
    val HAS_COMPLETED_ONBOARDING = booleanPreferencesKey("has_completed_onboarding")
    val ONLINE_AI_ENABLED = booleanPreferencesKey("online_ai_enabled")
    val ONLINE_AI_API_KEY = stringPreferencesKey("online_ai_api_key")
    val ONLINE_AI_MODEL = stringPreferencesKey("online_ai_model")
    val CLOUD_PROVIDER_MODE = stringPreferencesKey("cloud_provider_mode")
    val GITHUB_TOKEN = stringPreferencesKey("github_token_enc")
    val GITHUB_GIST_ID = stringPreferencesKey("github_gist_id")
    val GITHUB_REPO_NAME = stringPreferencesKey("github_repo_name")
    val GITHUB_REPO_BRANCH = stringPreferencesKey("github_repo_branch")
    val GITHUB_REPO_PATH = stringPreferencesKey("github_repo_path")
    val CUSTOM_CLOUD_URL = stringPreferencesKey("custom_cloud_url")
    val CUSTOM_CLOUD_USERNAME = stringPreferencesKey("custom_cloud_username")
    val CUSTOM_CLOUD_SECRET = stringPreferencesKey("custom_cloud_secret_enc")
    val CUSTOM_CLOUD_SLOT_OR_HEADER = stringPreferencesKey("custom_cloud_slot_or_header")
    val LAST_CLOUD_SYNC_AT = longPreferencesKey("last_cloud_sync_at")
    val LAST_CLOUD_SYNC_SUMMARY = stringPreferencesKey("last_cloud_sync_summary")
  }

  val userSettings: Flow<UserSettings> = context.deviceGuardPrefsDataStore.data
    .catch { e ->
      if (e is IOException) emit(androidx.datastore.preferences.core.emptyPreferences())
      else throw e
    }
    .map { prefs ->
      val hasAccent = prefs[Keys.HAS_CUSTOM_ACCENT] ?: false
      val accent = if (hasAccent) prefs[Keys.CUSTOM_ACCENT_ARGB] else null
      UserSettings(
        themeMode = runCatching {
          ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name)
        }.getOrDefault(ThemeMode.DARK),
        customAccentArgb = accent,
        customSecondaryArgb = prefs[Keys.CUSTOM_SECONDARY_ARGB],
        customBackgroundArgb = prefs[Keys.CUSTOM_BACKGROUND_ARGB],
        customSurfaceArgb = prefs[Keys.CUSTOM_SURFACE_ARGB],
        customGradientEndArgb = prefs[Keys.CUSTOM_GRADIENT_END_ARGB],
        backgroundStyle = runCatching {
          BackgroundStyle.valueOf(prefs[Keys.BACKGROUND_STYLE] ?: BackgroundStyle.RADIAL_GLOW.name)
        }.getOrDefault(BackgroundStyle.RADIAL_GLOW),
        cornerRadiusStyle = runCatching {
          CornerRadiusStyle.valueOf(prefs[Keys.CORNER_RADIUS_STYLE] ?: CornerRadiusStyle.BALANCED.name)
        }.getOrDefault(CornerRadiusStyle.BALANCED),
        cardBorderStyle = runCatching {
          CardBorderStyle.valueOf(prefs[Keys.CARD_BORDER_STYLE] ?: CardBorderStyle.SUBTLE.name)
        }.getOrDefault(CardBorderStyle.SUBTLE),
        surfaceOpacity = (prefs[Keys.SURFACE_OPACITY] ?: 1.0f).coerceIn(0.65f, 1.0f),
        fontScalePreset = runCatching {
          FontScalePreset.valueOf(prefs[Keys.FONT_SCALE_PRESET] ?: FontScalePreset.STANDARD.name)
        }.getOrDefault(FontScalePreset.STANDARD),
        uiScale = (prefs[Keys.UI_SCALE] ?: 1.0f).coerceIn(0.75f, 1.30f),
        useMonospaceHeaders = prefs[Keys.USE_MONOSPACE_HEADERS] ?: false,
        offlineMode = prefs[Keys.OFFLINE_MODE] ?: false,
        autoScanOnLaunch = prefs[Keys.AUTO_SCAN_ON_LAUNCH] ?: true,
        scanDepth = runCatching {
          ScanDepth.valueOf(prefs[Keys.SCAN_DEPTH] ?: ScanDepth.DEEP.name)
        }.getOrDefault(ScanDepth.DEEP),
        autoRescanPrompt = prefs[Keys.AUTO_RESCAN_PROMPT] ?: true,
        includeSpecsInReport = prefs[Keys.INCLUDE_SPECS_IN_REPORT] ?: true,
        historyRetentionLimit = prefs[Keys.HISTORY_RETENTION_LIMIT] ?: 50,
        performanceMode = runCatching {
          PerformanceMode.valueOf(prefs[Keys.PERFORMANCE_MODE] ?: PerformanceMode.STANDARD.name)
        }.getOrDefault(PerformanceMode.STANDARD),
        preferMaxRefreshRate = prefs[Keys.PREFER_MAX_REFRESH] ?: false,
        targetRefreshRateCapHz = prefs[Keys.TARGET_REFRESH_CAP_HZ] ?: 0,
        sustainedPerformanceMode = prefs[Keys.SUSTAINED_PERFORMANCE_MODE] ?: false,
        reduceMotionEffects = prefs[Keys.REDUCE_MOTION_EFFECTS] ?: false,
        trimMemoryOnOptimize = prefs[Keys.TRIM_MEMORY_ON_OPTIMIZE] ?: true,
        autoThermalGuard = prefs[Keys.AUTO_THERMAL_GUARD] ?: true,
        keepScreenAwakeInGaming = prefs[Keys.KEEP_SCREEN_AWAKE_GAMING] ?: true,
        bestBenchmarkScore = prefs[Keys.BEST_BENCHMARK_SCORE] ?: 0,
        lastOptimizedAtMillis = prefs[Keys.LAST_OPTIMIZED_AT] ?: 0L,
        lastOptimizerProfile = prefs[Keys.LAST_OPTIMIZER_PROFILE] ?: "",
        hasCompletedOnboarding = prefs[Keys.HAS_COMPLETED_ONBOARDING] ?: false,
        onlineAiEnabled = prefs[Keys.ONLINE_AI_ENABLED] ?: false,
        onlineAiApiKey = prefs[Keys.ONLINE_AI_API_KEY] ?: "",
        onlineAiModel = prefs[Keys.ONLINE_AI_MODEL] ?: "gemini-2.5-flash",
        cloudProviderMode = runCatching {
          CloudProviderMode.valueOf(prefs[Keys.CLOUD_PROVIDER_MODE] ?: CloudProviderMode.NONE.name)
        }.getOrDefault(CloudProviderMode.NONE),
        githubToken = CloudSecretVault.decrypt(prefs[Keys.GITHUB_TOKEN] ?: ""),
        githubGistId = prefs[Keys.GITHUB_GIST_ID] ?: "",
        githubRepoOwnerSlashName = prefs[Keys.GITHUB_REPO_NAME] ?: "",
        githubRepoBranch = (prefs[Keys.GITHUB_REPO_BRANCH] ?: "main").ifBlank { "main" },
        githubRepoPath = (prefs[Keys.GITHUB_REPO_PATH] ?: "backups/deviceguard_cloud_backup.json")
          .ifBlank { "backups/deviceguard_cloud_backup.json" },
        customCloudUrl = prefs[Keys.CUSTOM_CLOUD_URL] ?: "",
        customCloudUsername = prefs[Keys.CUSTOM_CLOUD_USERNAME] ?: "",
        customCloudSecret = CloudSecretVault.decrypt(prefs[Keys.CUSTOM_CLOUD_SECRET] ?: ""),
        customCloudSlotOrHeader = (prefs[Keys.CUSTOM_CLOUD_SLOT_OR_HEADER] ?: "primary").ifBlank { "primary" },
        lastCloudSyncAtMillis = prefs[Keys.LAST_CLOUD_SYNC_AT] ?: 0L,
        lastCloudSyncSummary = prefs[Keys.LAST_CLOUD_SYNC_SUMMARY] ?: "",
      )
    }

  suspend fun setThemeMode(mode: ThemeMode) {
    context.deviceGuardPrefsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
  }

  suspend fun setCustomAccent(argb: Long?) {
    context.deviceGuardPrefsDataStore.edit {
      if (argb == null) {
        it[Keys.HAS_CUSTOM_ACCENT] = false
        it.remove(Keys.CUSTOM_ACCENT_ARGB)
      } else {
        it[Keys.HAS_CUSTOM_ACCENT] = true
        it[Keys.CUSTOM_ACCENT_ARGB] = argb
      }
    }
  }

  suspend fun setCustomSecondary(argb: Long?) {
    context.deviceGuardPrefsDataStore.edit {
      if (argb == null) it.remove(Keys.CUSTOM_SECONDARY_ARGB) else it[Keys.CUSTOM_SECONDARY_ARGB] = argb
    }
  }

  suspend fun setCustomBackground(argb: Long?) {
    context.deviceGuardPrefsDataStore.edit {
      if (argb == null) it.remove(Keys.CUSTOM_BACKGROUND_ARGB) else it[Keys.CUSTOM_BACKGROUND_ARGB] = argb
    }
  }

  suspend fun setCustomSurface(argb: Long?) {
    context.deviceGuardPrefsDataStore.edit {
      if (argb == null) it.remove(Keys.CUSTOM_SURFACE_ARGB) else it[Keys.CUSTOM_SURFACE_ARGB] = argb
    }
  }

  suspend fun setCustomGradientEnd(argb: Long?) {
    context.deviceGuardPrefsDataStore.edit {
      if (argb == null) it.remove(Keys.CUSTOM_GRADIENT_END_ARGB) else it[Keys.CUSTOM_GRADIENT_END_ARGB] = argb
    }
  }

  suspend fun setBackgroundStyle(style: BackgroundStyle) {
    context.deviceGuardPrefsDataStore.edit { it[Keys.BACKGROUND_STYLE] = style.name }
  }

  suspend fun setCornerRadiusStyle(style: CornerRadiusStyle) {
    context.deviceGuardPrefsDataStore.edit { it[Keys.CORNER_RADIUS_STYLE] = style.name }
  }

  suspend fun setCardBorderStyle(style: CardBorderStyle) {
    context.deviceGuardPrefsDataStore.edit { it[Keys.CARD_BORDER_STYLE] = style.name }
  }

  suspend fun setSurfaceOpacity(opacity: Float) {
    context.deviceGuardPrefsDataStore.edit { it[Keys.SURFACE_OPACITY] = opacity.coerceIn(0.65f, 1.0f) }
  }

  suspend fun setFontScalePreset(preset: FontScalePreset) {
    context.deviceGuardPrefsDataStore.edit { it[Keys.FONT_SCALE_PRESET] = preset.name }
  }

  suspend fun setUiScale(scale: Float) {
    context.deviceGuardPrefsDataStore.edit { it[Keys.UI_SCALE] = scale.coerceIn(0.75f, 1.30f) }
  }

  suspend fun setUseMonospaceHeaders(enabled: Boolean) {
    context.deviceGuardPrefsDataStore.edit { it[Keys.USE_MONOSPACE_HEADERS] = enabled }
  }

  suspend fun applyFullThemePreset(
    mode: ThemeMode,
    accentArgb: Long?,
    secondaryArgb: Long?,
    backgroundArgb: Long?,
    surfaceArgb: Long?,
    gradientEndArgb: Long?,
    backgroundStyle: BackgroundStyle,
    cornerStyle: CornerRadiusStyle,
    borderStyle: CardBorderStyle,
  ) {
    context.deviceGuardPrefsDataStore.edit { prefs ->
      prefs[Keys.THEME_MODE] = mode.name
      if (accentArgb == null) {
        prefs[Keys.HAS_CUSTOM_ACCENT] = false
        prefs.remove(Keys.CUSTOM_ACCENT_ARGB)
      } else {
        prefs[Keys.HAS_CUSTOM_ACCENT] = true
        prefs[Keys.CUSTOM_ACCENT_ARGB] = accentArgb
      }
      if (secondaryArgb == null) prefs.remove(Keys.CUSTOM_SECONDARY_ARGB) else prefs[Keys.CUSTOM_SECONDARY_ARGB] = secondaryArgb
      if (backgroundArgb == null) prefs.remove(Keys.CUSTOM_BACKGROUND_ARGB) else prefs[Keys.CUSTOM_BACKGROUND_ARGB] = backgroundArgb
      if (surfaceArgb == null) prefs.remove(Keys.CUSTOM_SURFACE_ARGB) else prefs[Keys.CUSTOM_SURFACE_ARGB] = surfaceArgb
      if (gradientEndArgb == null) prefs.remove(Keys.CUSTOM_GRADIENT_END_ARGB) else prefs[Keys.CUSTOM_GRADIENT_END_ARGB] = gradientEndArgb
      prefs[Keys.BACKGROUND_STYLE] = backgroundStyle.name
      prefs[Keys.CORNER_RADIUS_STYLE] = cornerStyle.name
      prefs[Keys.CARD_BORDER_STYLE] = borderStyle.name
    }
  }

  suspend fun resetAllThemeSettings() {
    context.deviceGuardPrefsDataStore.edit { prefs ->
      prefs[Keys.THEME_MODE] = ThemeMode.DARK.name
      prefs[Keys.HAS_CUSTOM_ACCENT] = false
      prefs.remove(Keys.CUSTOM_ACCENT_ARGB)
      prefs.remove(Keys.CUSTOM_SECONDARY_ARGB)
      prefs.remove(Keys.CUSTOM_BACKGROUND_ARGB)
      prefs.remove(Keys.CUSTOM_SURFACE_ARGB)
      prefs.remove(Keys.CUSTOM_GRADIENT_END_ARGB)
      prefs[Keys.BACKGROUND_STYLE] = BackgroundStyle.RADIAL_GLOW.name
      prefs[Keys.CORNER_RADIUS_STYLE] = CornerRadiusStyle.BALANCED.name
      prefs[Keys.CARD_BORDER_STYLE] = CardBorderStyle.SUBTLE.name
      prefs[Keys.SURFACE_OPACITY] = 1.0f
      prefs[Keys.FONT_SCALE_PRESET] = FontScalePreset.STANDARD.name
      prefs[Keys.USE_MONOSPACE_HEADERS] = false
    }
  }

  suspend fun setOfflineMode(enabled: Boolean) {
    context.deviceGuardPrefsDataStore.edit { it[Keys.OFFLINE_MODE] = enabled }
  }

  suspend fun setAutoScanOnLaunch(enabled: Boolean) {
    context.deviceGuardPrefsDataStore.edit { it[Keys.AUTO_SCAN_ON_LAUNCH] = enabled }
  }

  suspend fun setScanDepth(depth: ScanDepth) {
    context.deviceGuardPrefsDataStore.edit { it[Keys.SCAN_DEPTH] = depth.name }
  }

  suspend fun setAutoRescanPrompt(enabled: Boolean) {
    context.deviceGuardPrefsDataStore.edit { it[Keys.AUTO_RESCAN_PROMPT] = enabled }
  }

  suspend fun setIncludeSpecsInReport(enabled: Boolean) {
    context.deviceGuardPrefsDataStore.edit { it[Keys.INCLUDE_SPECS_IN_REPORT] = enabled }
  }

  suspend fun setHistoryRetentionLimit(limit: Int) {
    context.deviceGuardPrefsDataStore.edit { it[Keys.HISTORY_RETENTION_LIMIT] = limit }
  }

  suspend fun setPerformanceMode(mode: PerformanceMode) {
    context.deviceGuardPrefsDataStore.edit {
      it[Keys.PERFORMANCE_MODE] = mode.name
      when (mode) {
        PerformanceMode.BATTERY_EXTREME -> {
          it[Keys.PREFER_MAX_REFRESH] = false
          it[Keys.TARGET_REFRESH_CAP_HZ] = 60
          it[Keys.SUSTAINED_PERFORMANCE_MODE] = false
          it[Keys.REDUCE_MOTION_EFFECTS] = true
        }
        PerformanceMode.STANDARD -> {
          it[Keys.PREFER_MAX_REFRESH] = false
          it[Keys.TARGET_REFRESH_CAP_HZ] = 0
          it[Keys.SUSTAINED_PERFORMANCE_MODE] = false
          it[Keys.REDUCE_MOTION_EFFECTS] = false
        }
        PerformanceMode.FAST_HOME -> {
          it[Keys.REDUCE_MOTION_EFFECTS] = true
          it[Keys.SUSTAINED_PERFORMANCE_MODE] = false
        }
        PerformanceMode.GAMING -> {
          it[Keys.PREFER_MAX_REFRESH] = true
          it[Keys.TARGET_REFRESH_CAP_HZ] = 0
          it[Keys.SUSTAINED_PERFORMANCE_MODE] = true
          it[Keys.REDUCE_MOTION_EFFECTS] = true
        }
      }
    }
  }

  suspend fun setPreferMaxRefreshRate(enabled: Boolean) {
    context.deviceGuardPrefsDataStore.edit { it[Keys.PREFER_MAX_REFRESH] = enabled }
  }

  suspend fun setTargetRefreshRateCapHz(hz: Int) {
    context.deviceGuardPrefsDataStore.edit {
      it[Keys.TARGET_REFRESH_CAP_HZ] = hz
      it[Keys.PREFER_MAX_REFRESH] = hz != 60
    }
  }

  suspend fun setSustainedPerformanceMode(enabled: Boolean) {
    context.deviceGuardPrefsDataStore.edit { it[Keys.SUSTAINED_PERFORMANCE_MODE] = enabled }
  }

  suspend fun setReduceMotionEffects(enabled: Boolean) {
    context.deviceGuardPrefsDataStore.edit { it[Keys.REDUCE_MOTION_EFFECTS] = enabled }
  }

  suspend fun setTrimMemoryOnOptimize(enabled: Boolean) {
    context.deviceGuardPrefsDataStore.edit { it[Keys.TRIM_MEMORY_ON_OPTIMIZE] = enabled }
  }

  suspend fun setAutoThermalGuard(enabled: Boolean) {
    context.deviceGuardPrefsDataStore.edit { it[Keys.AUTO_THERMAL_GUARD] = enabled }
  }

  suspend fun setKeepScreenAwakeInGaming(enabled: Boolean) {
    context.deviceGuardPrefsDataStore.edit { it[Keys.KEEP_SCREEN_AWAKE_GAMING] = enabled }
  }

  suspend fun recordBenchmarkBest(score: Int) {
    context.deviceGuardPrefsDataStore.edit {
      val prev = it[Keys.BEST_BENCHMARK_SCORE] ?: 0
      if (score > prev) {
        it[Keys.BEST_BENCHMARK_SCORE] = score
      }
    }
  }

  suspend fun recordOptimizationRun(profileLabel: String) {
    context.deviceGuardPrefsDataStore.edit {
      it[Keys.LAST_OPTIMIZED_AT] = System.currentTimeMillis()
      it[Keys.LAST_OPTIMIZER_PROFILE] = profileLabel
    }
  }

  suspend fun setOnboardingCompleted(completed: Boolean) {
    context.deviceGuardPrefsDataStore.edit {
      it[Keys.HAS_COMPLETED_ONBOARDING] = completed
    }
  }

  suspend fun setOnlineAiConfig(enabled: Boolean, apiKey: String, model: String) {
    context.deviceGuardPrefsDataStore.edit {
      it[Keys.ONLINE_AI_ENABLED] = enabled
      it[Keys.ONLINE_AI_API_KEY] = apiKey.trim()
      it[Keys.ONLINE_AI_MODEL] = model.trim().ifBlank { "gemini-2.5-flash" }
    }
  }

  suspend fun setCloudProviderMode(mode: CloudProviderMode) {
    context.deviceGuardPrefsDataStore.edit {
      it[Keys.CLOUD_PROVIDER_MODE] = mode.name
    }
  }

  suspend fun saveGitHubCloudConfig(
    mode: CloudProviderMode,
    token: String,
    gistId: String,
    repoOwnerSlashName: String,
    branch: String,
    path: String,
  ) {
    context.deviceGuardPrefsDataStore.edit {
      it[Keys.CLOUD_PROVIDER_MODE] = mode.name
      it[Keys.GITHUB_TOKEN] = CloudSecretVault.encrypt(token)
      it[Keys.GITHUB_GIST_ID] = gistId.trim()
      it[Keys.GITHUB_REPO_NAME] = repoOwnerSlashName.trim()
      it[Keys.GITHUB_REPO_BRANCH] = branch.trim().ifBlank { "main" }
      it[Keys.GITHUB_REPO_PATH] = path.trim().trimStart('/').ifBlank { "backups/deviceguard_cloud_backup.json" }
    }
  }

  suspend fun updateGitHubGistId(gistId: String) {
    context.deviceGuardPrefsDataStore.edit {
      it[Keys.GITHUB_GIST_ID] = gistId.trim()
    }
  }

  suspend fun updateGitHubToken(token: String) {
    context.deviceGuardPrefsDataStore.edit {
      it[Keys.GITHUB_TOKEN] = CloudSecretVault.encrypt(token)
    }
  }

  suspend fun saveCustomCloudConfig(
    mode: CloudProviderMode,
    url: String,
    usernameOrTable: String,
    secret: String,
    slotOrHeader: String,
  ) {
    context.deviceGuardPrefsDataStore.edit {
      it[Keys.CLOUD_PROVIDER_MODE] = mode.name
      it[Keys.CUSTOM_CLOUD_URL] = url.trim()
      it[Keys.CUSTOM_CLOUD_USERNAME] = usernameOrTable.trim()
      it[Keys.CUSTOM_CLOUD_SECRET] = CloudSecretVault.encrypt(secret)
      it[Keys.CUSTOM_CLOUD_SLOT_OR_HEADER] = slotOrHeader.trim().ifBlank { "primary" }
    }
  }

  suspend fun recordCloudSyncResult(summary: String) {
    context.deviceGuardPrefsDataStore.edit {
      it[Keys.LAST_CLOUD_SYNC_AT] = System.currentTimeMillis()
      it[Keys.LAST_CLOUD_SYNC_SUMMARY] = summary
    }
  }

  suspend fun clearCloudCredentials() {
    context.deviceGuardPrefsDataStore.edit {
      it[Keys.CLOUD_PROVIDER_MODE] = CloudProviderMode.NONE.name
      it.remove(Keys.GITHUB_TOKEN)
      it.remove(Keys.GITHUB_GIST_ID)
      it.remove(Keys.GITHUB_REPO_NAME)
      it.remove(Keys.GITHUB_REPO_BRANCH)
      it.remove(Keys.GITHUB_REPO_PATH)
      it.remove(Keys.CUSTOM_CLOUD_URL)
      it.remove(Keys.CUSTOM_CLOUD_USERNAME)
      it.remove(Keys.CUSTOM_CLOUD_SECRET)
      it.remove(Keys.CUSTOM_CLOUD_SLOT_OR_HEADER)
      it.remove(Keys.LAST_CLOUD_SYNC_AT)
      it.remove(Keys.LAST_CLOUD_SYNC_SUMMARY)
    }
  }
}
