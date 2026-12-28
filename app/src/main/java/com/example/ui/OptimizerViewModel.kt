package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.benchmark.BenchmarkResult
import com.example.core.benchmark.PerformanceBenchmarkEngine
import com.example.core.optimizer.OptimizerActionReceipt
import com.example.core.optimizer.OptimizerEngine
import com.example.core.optimizer.OptimizerProfile
import com.example.core.scanner.RemediationExecutor
import com.example.data.PerformanceMode
import com.example.data.UserPreferencesRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class OptimizerUiState(
  val isOptimizing: Boolean = false,
  val optimizeProgress: Float = 0f,
  val optimizeStatus: String = "",
  val lastReceipt: OptimizerActionReceipt? = null,
  val isBenchmarking: Boolean = false,
  val benchmarkProgress: Float = 0f,
  val benchmarkStatus: String = "",
  val lastBenchmark: BenchmarkResult? = null,
  val isPinging: Boolean = false,
  val pingMs: Int? = null,
  val pingFailed: Boolean = false,
  val fpsMeterActive: Boolean = false,
  val liveFps: Float = 0f,
  val liveFrameTimeMs: Float = 0f,
  val fpsSamples: List<Float> = emptyList(),
)

class OptimizerViewModel(
  private val optimizerEngine: OptimizerEngine,
  private val benchmarkEngine: PerformanceBenchmarkEngine,
  private val preferencesRepository: UserPreferencesRepository,
  private val remediation: RemediationExecutor,
) : ViewModel() {

  private val _uiState = MutableStateFlow(OptimizerUiState())
  val uiState: StateFlow<OptimizerUiState> = _uiState.asStateFlow()

  private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
  val messages: SharedFlow<String> = _messages.asSharedFlow()

  fun setPerformanceMode(mode: PerformanceMode) {
    viewModelScope.launch {
      preferencesRepository.setPerformanceMode(mode)
      _messages.tryEmit("Mode switched to ${mode.label}")
    }
  }

  fun setPreferMaxRefreshRate(enabled: Boolean) {
    viewModelScope.launch {
      preferencesRepository.setPreferMaxRefreshRate(enabled)
      _messages.tryEmit(if (enabled) "Max refresh rate requested (up to 120Hz/144Hz)" else "Standard refresh rate restored")
    }
  }

  fun setKeepScreenAwake(enabled: Boolean) {
    viewModelScope.launch {
      preferencesRepository.setKeepScreenAwakeInGaming(enabled)
    }
  }

  fun runOptimization(profile: OptimizerProfile, onCompleteRefreshCare: () -> Unit = {}) {
    if (_uiState.value.isOptimizing) return
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isOptimizing = true,
          optimizeProgress = 0.05f,
          optimizeStatus = "Preparing ${profile.label} optimization…",
        )
      }
      profile.suggestedMode?.let { mode ->
        preferencesRepository.setPerformanceMode(mode)
      }
      runCatching {
        optimizerEngine.runOptimization(profile) { progress, status ->
          _uiState.update { it.copy(optimizeProgress = progress, optimizeStatus = status) }
        }
      }.onSuccess { receipt ->
        preferencesRepository.recordOptimizationRun(profile.label)
        _uiState.update {
          it.copy(
            isOptimizing = false,
            optimizeProgress = 1f,
            optimizeStatus = "Done in ${receipt.durationMs}ms",
            lastReceipt = receipt,
          )
        }
        onCompleteRefreshCare()
        _messages.tryEmit("${profile.label} complete • ${receipt.durationMs}ms")
      }.onFailure { err ->
        _uiState.update { it.copy(isOptimizing = false, optimizeStatus = "") }
        _messages.tryEmit(err.localizedMessage ?: "Optimization failed.")
      }
    }
  }

  fun runBenchmark() {
    if (_uiState.value.isBenchmarking) return
    viewModelScope.launch {
      val prevBest = preferencesRepository.userSettings.first().bestBenchmarkScore
      _uiState.update {
        it.copy(
          isBenchmarking = true,
          benchmarkProgress = 0.05f,
          benchmarkStatus = "Starting hardware benchmark…",
        )
      }
      runCatching {
        benchmarkEngine.runFullBenchmark(prevBest) { progress, status ->
          _uiState.update { it.copy(benchmarkProgress = progress, benchmarkStatus = status) }
        }
      }.onSuccess { result ->
        if (result.isNewPersonalBest) {
          preferencesRepository.recordBenchmarkBest(result.overallScore)
        }
        _uiState.update {
          it.copy(
            isBenchmarking = false,
            benchmarkProgress = 1f,
            benchmarkStatus = "",
            lastBenchmark = result,
          )
        }
        _messages.tryEmit(
          if (result.isNewPersonalBest) "New Personal Best: ${result.overallScore}!"
          else "Benchmark score: ${result.overallScore}"
        )
      }.onFailure { err ->
        _uiState.update { it.copy(isBenchmarking = false, benchmarkStatus = "") }
        _messages.tryEmit(err.localizedMessage ?: "Benchmark failed.")
      }
    }
  }

  fun runGamingPingTest() {
    if (_uiState.value.isPinging) return
    viewModelScope.launch {
      _uiState.update { it.copy(isPinging = true, pingFailed = false) }
      val ping = benchmarkEngine.measureGamingPingMs()
      _uiState.update {
        it.copy(
          isPinging = false,
          pingMs = ping,
          pingFailed = ping == null,
        )
      }
    }
  }

  fun toggleFpsMeter() {
    _uiState.update {
      val next = !it.fpsMeterActive
      it.copy(
        fpsMeterActive = next,
        liveFps = if (!next) 0f else it.liveFps,
        liveFrameTimeMs = if (!next) 0f else it.liveFrameTimeMs,
        fpsSamples = if (!next) emptyList() else it.fpsSamples,
      )
    }
  }

  fun recordFpsSample(fps: Float, frameTimeMs: Float) {
    _uiState.update { state ->
      val trimmed = (state.fpsSamples + fps).takeLast(32)
      state.copy(liveFps = fps, liveFrameTimeMs = frameTimeMs, fpsSamples = trimmed)
    }
  }

  fun openDnd() {
    if (!remediation.openDndSettings()) _messages.tryEmit("Do Not Disturb settings unavailable.")
  }

  fun openDisplay() {
    if (!remediation.openDisplaySettings()) _messages.tryEmit("Display settings unavailable.")
  }

  fun openDeveloperOptions() {
    if (!remediation.openDeveloperOptions()) _messages.tryEmit("Developer options unavailable.")
  }

  fun openBatterySaver() {
    if (!remediation.openBatterySaverSettings()) _messages.tryEmit("Battery Saver settings unavailable.")
  }

  fun openWifi() {
    if (!remediation.openWirelessSettings()) _messages.tryEmit("Wi-Fi settings unavailable.")
  }

  fun copySpeedCommands() {
    val cmd = """
      adb shell settings put global window_animation_scale 0.5
      adb shell settings put global transition_animation_scale 0.5
      adb shell settings put global animator_duration_scale 0.5
    """.trimIndent()
    remediation.copyToClipboard("Android 0.5x Speed Commands", cmd)
    _messages.tryEmit("Copied 0.5x animation speed ADB commands")
  }

  class Factory(
    private val optimizerEngine: OptimizerEngine,
    private val benchmarkEngine: PerformanceBenchmarkEngine,
    private val preferencesRepository: UserPreferencesRepository,
    private val remediation: RemediationExecutor,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
      OptimizerViewModel(optimizerEngine, benchmarkEngine, preferencesRepository, remediation) as T
  }
}
