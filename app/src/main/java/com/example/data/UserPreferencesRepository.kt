package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.deviceGuardPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
  name = "deviceguard_settings",
)

enum class ThemeMode(val label: String) {
  SYSTEM("System"),
  DARK("Dark"),
  LIGHT("Light"),
}

enum class ScanDepth(val label: String, val description: String) {
  STANDARD("Standard", "Fast 14-probe root, system & keystore audit"),
  DEEP("Deep", "Full 24-probe audit including encryption, VPN, biometrics & thermal"),
}

enum class PerformanceMode(val label: String, val subtitle: String) {
  STANDARD("Balanced", "Normal visuals and standard refresh rate"),
  FAST_HOME("Ultra Fast", "Strips UI animations and glow effects for maximum speed"),
  GAMING("Gaming", "Unlocks max Hz refresh, keeps screen awake & leans out UI"),
}

data class UserSettings(
  val themeMode: ThemeMode = ThemeMode.DARK,
  val customAccentArgb: Long? = null,
  val autoScanOnLaunch: Boolean = true,
  val scanDepth: ScanDepth = ScanDepth.DEEP,
  val autoRescanPrompt: Boolean = true,
  val includeSpecsInReport: Boolean = true,
  val historyRetentionLimit: Int = 50,
  val performanceMode: PerformanceMode = PerformanceMode.STANDARD,
  val preferMaxRefreshRate: Boolean = false,
  val keepScreenAwakeInGaming: Boolean = true,
  val bestBenchmarkScore: Int = 0,
  val lastOptimizedAtMillis: Long = 0L,
  val lastOptimizerProfile: String = "",
) {
  val isFastHomeActive: Boolean
    get() = performanceMode == PerformanceMode.FAST_HOME || performanceMode == PerformanceMode.GAMING
}

class UserPreferencesRepository(private val context: Context) {

  private object Keys {
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val CUSTOM_ACCENT_ARGB = longPreferencesKey("custom_accent_argb")
    val HAS_CUSTOM_ACCENT = booleanPreferencesKey("has_custom_accent")
    val AUTO_SCAN_ON_LAUNCH = booleanPreferencesKey("auto_scan_on_launch")
    val SCAN_DEPTH = stringPreferencesKey("scan_depth")
    val AUTO_RESCAN_PROMPT = booleanPreferencesKey("auto_rescan_prompt")
    val INCLUDE_SPECS_IN_REPORT = booleanPreferencesKey("include_specs_in_report")
    val HISTORY_RETENTION_LIMIT = intPreferencesKey("history_retention_limit")
    val PERFORMANCE_MODE = stringPreferencesKey("performance_mode")
    val PREFER_MAX_REFRESH = booleanPreferencesKey("prefer_max_refresh_rate")
    val KEEP_SCREEN_AWAKE_GAMING = booleanPreferencesKey("keep_screen_awake_gaming")
    val BEST_BENCHMARK_SCORE = intPreferencesKey("best_benchmark_score")
    val LAST_OPTIMIZED_AT = longPreferencesKey("last_optimized_at")
    val LAST_OPTIMIZER_PROFILE = stringPreferencesKey("last_optimizer_profile")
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
        keepScreenAwakeInGaming = prefs[Keys.KEEP_SCREEN_AWAKE_GAMING] ?: true,
        bestBenchmarkScore = prefs[Keys.BEST_BENCHMARK_SCORE] ?: 0,
        lastOptimizedAtMillis = prefs[Keys.LAST_OPTIMIZED_AT] ?: 0L,
        lastOptimizerProfile = prefs[Keys.LAST_OPTIMIZER_PROFILE] ?: "",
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
      if (mode == PerformanceMode.GAMING) {
        it[Keys.PREFER_MAX_REFRESH] = true
      } else if (mode == PerformanceMode.STANDARD) {
        it[Keys.PREFER_MAX_REFRESH] = false
      }
    }
  }

  suspend fun setPreferMaxRefreshRate(enabled: Boolean) {
    context.deviceGuardPrefsDataStore.edit { it[Keys.PREFER_MAX_REFRESH] = enabled }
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
}
