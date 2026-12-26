package com.example

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class VariableHzPhase {
    STOPPED,
    TOUCH_ACTIVE,
    IDLE_LOW,
    SCREEN_OFF
}

enum class InputDetectorSource {
    STANDBY,
    ROOT_GETEVENT,
    OVERLAY_FALLBACK
}

data class VariableHzConfig(
    val highMode: DisplayMode = DisplayMode.HZ_120,
    val lowMode: DisplayMode = DisplayMode.HZ_45,
    val timeoutMs: Long = 2_000L
)

data class VariableHzRuntimeState(
    val isRunning: Boolean = false,
    val phase: VariableHzPhase = VariableHzPhase.STOPPED,
    val currentTargetMode: DisplayMode? = null,
    val detectorSource: InputDetectorSource = InputDetectorSource.STANDBY,
    val detectorDetail: String = "",
    val lastTouchTimestampMs: Long = 0L,
    val lastSwitchResult: ShellResult? = null
)

/**
 * Shared in-process state hub & SharedPreferences persistence for Variable Hz settings
 * so [VariableHzService] and [RefreshLockViewModel] remain synchronized.
 */
object VariableHzController {
    private const val PREFS_NAME = "refresh_lock_prefs"
    private const val KEY_VAR_HIGH_MODE_ID = "var_hz_high_mode_id"
    private const val KEY_VAR_LOW_MODE_ID = "var_hz_low_mode_id"
    private const val KEY_VAR_TIMEOUT_MS = "var_hz_timeout_ms"
    private const val KEY_VAR_ENABLED = "var_hz_enabled"

    const val MIN_TIMEOUT_MS = 500L
    const val MAX_TIMEOUT_MS = 10_000L
    const val DEFAULT_TIMEOUT_MS = 2_000L

    private val _runtimeState = MutableStateFlow(VariableHzRuntimeState())
    val runtimeState: StateFlow<VariableHzRuntimeState> = _runtimeState.asStateFlow()

    fun loadConfig(context: Context): VariableHzConfig {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val high = DisplayMode.fromModeId(
            prefs.getInt(KEY_VAR_HIGH_MODE_ID, DisplayMode.HZ_120.modeId)
        )?.takeIf { it != DisplayMode.AUTO } ?: DisplayMode.HZ_120

        val low = DisplayMode.fromModeId(
            prefs.getInt(KEY_VAR_LOW_MODE_ID, DisplayMode.HZ_45.modeId)
        )?.takeIf { it != DisplayMode.AUTO } ?: DisplayMode.HZ_45

        val safeConfig = normalizeRange(high, low)
        val timeout = prefs.getLong(KEY_VAR_TIMEOUT_MS, DEFAULT_TIMEOUT_MS)
            .coerceIn(MIN_TIMEOUT_MS, MAX_TIMEOUT_MS)

        return safeConfig.copy(timeoutMs = timeout)
    }

    fun saveConfig(context: Context, config: VariableHzConfig) {
        val normalized = normalizeRange(config.highMode, config.lowMode).copy(
            timeoutMs = config.timeoutMs.coerceIn(MIN_TIMEOUT_MS, MAX_TIMEOUT_MS)
        )
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_VAR_HIGH_MODE_ID, normalized.highMode.modeId)
            .putInt(KEY_VAR_LOW_MODE_ID, normalized.lowMode.modeId)
            .putLong(KEY_VAR_TIMEOUT_MS, normalized.timeoutMs)
            .apply()
    }

    fun setServicePreferredEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_VAR_ENABLED, enabled)
            .apply()
    }

    fun isServicePreferredEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_VAR_ENABLED, false)

    fun normalizeRange(high: DisplayMode, low: DisplayMode): VariableHzConfig {
        val validHigh = if (high == DisplayMode.AUTO) DisplayMode.HZ_120 else high
        val validLow = if (low == DisplayMode.AUTO) DisplayMode.HZ_45 else low
        val highHz = validHigh.hz ?: 120
        val lowHz = validLow.hz ?: 45

        return if (highHz > lowHz) {
            VariableHzConfig(highMode = validHigh, lowMode = validLow)
        } else {
            val fallbackLow = DisplayMode.fixedModes
                .filter { (it.hz ?: 0) < highHz }
                .maxByOrNull { it.hz ?: 0 }
                ?: DisplayMode.HZ_45
            val fallbackHigh = if (validHigh == DisplayMode.HZ_45) DisplayMode.HZ_60 else validHigh
            VariableHzConfig(highMode = fallbackHigh, lowMode = fallbackLow)
        }
    }

    internal fun updateRuntime(transform: (VariableHzRuntimeState) -> VariableHzRuntimeState) {
        _runtimeState.update(transform)
    }

    internal fun resetRuntime() {
        _runtimeState.value = VariableHzRuntimeState()
    }
}
