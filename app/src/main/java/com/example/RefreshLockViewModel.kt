package com.example

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class RootStatus {
    CHECKING,
    GRANTED,
    DENIED
}

data class RefreshLockUiState(
    val rootStatus: RootStatus = RootStatus.CHECKING,
    val activeStatus: ActiveDisplayStatus? = null,
    val selectedMode: DisplayMode = DisplayMode.AUTO,
    val hardLockEnabled: Boolean = false,
    val ksuModuleEnabled: Boolean = false,
    val isPolling: Boolean = false,
    val isExecuting: Boolean = false,
    val lastResult: ShellResult? = null,
    val consoleExpanded: Boolean = true,
    val pendingFeedback: String? = null
)

class RefreshLockViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _uiState = MutableStateFlow(
        RefreshLockUiState(
            hardLockEnabled = prefs.getBoolean(KEY_HARD_LOCK, false),
            selectedMode = DisplayMode.fromModeId(prefs.getInt(KEY_LAST_MODE_ID, DisplayMode.AUTO.modeId))
                ?: DisplayMode.AUTO
        )
    )
    val uiState: StateFlow<RefreshLockUiState> = _uiState.asStateFlow()

    init {
        initializeEnvironment()
    }

    fun initializeEnvironment() {
        viewModelScope.launch {
            _uiState.update { it.copy(rootStatus = RootStatus.CHECKING, isPolling = true) }
            val rootCheck = ShellHelper.checkRootAccess()
            val granted = ShellHelper.hasRootUid(rootCheck)

            if (!granted) {
                _uiState.update {
                    it.copy(
                        rootStatus = RootStatus.DENIED,
                        isPolling = false,
                        lastResult = rootCheck
                    )
                }
                return@launch
            }

            val ksuInstalled = RefreshRateManager.checkKsuModuleInstalled()
            val (activeStatus, pollResult) = RefreshRateManager.pollActiveStatus()
            val inferredMode = activeStatus.activeMode ?: _uiState.value.selectedMode

            _uiState.update {
                it.copy(
                    rootStatus = RootStatus.GRANTED,
                    activeStatus = activeStatus,
                    selectedMode = inferredMode,
                    ksuModuleEnabled = ksuInstalled,
                    isPolling = false,
                    lastResult = pollResult
                )
            }
        }
    }

    fun pollStatus() {
        if (_uiState.value.isPolling || _uiState.value.isExecuting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isPolling = true) }
            if (_uiState.value.rootStatus != RootStatus.GRANTED) {
                val rootCheck = ShellHelper.checkRootAccess()
                if (!ShellHelper.hasRootUid(rootCheck)) {
                    _uiState.update {
                        it.copy(
                            rootStatus = RootStatus.DENIED,
                            isPolling = false,
                            lastResult = rootCheck
                        )
                    }
                    return@launch
                }
                _uiState.update { it.copy(rootStatus = RootStatus.GRANTED) }
            }

            val (status, result) = RefreshRateManager.pollActiveStatus()
            _uiState.update {
                it.copy(
                    activeStatus = status,
                    isPolling = false,
                    lastResult = result
                )
            }
        }
    }

    fun selectMode(mode: DisplayMode) {
        if (_uiState.value.isExecuting) return
        val hardLock = _uiState.value.hardLockEnabled
        val ksuEnabled = _uiState.value.ksuModuleEnabled

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isExecuting = true,
                    selectedMode = mode
                )
            }
            prefs.edit().putInt(KEY_LAST_MODE_ID, mode.modeId).apply()

            if (_uiState.value.rootStatus != RootStatus.GRANTED) {
                val rootCheck = ShellHelper.checkRootAccess()
                if (!ShellHelper.hasRootUid(rootCheck)) {
                    _uiState.update {
                        it.copy(
                            rootStatus = RootStatus.DENIED,
                            isExecuting = false,
                            lastResult = rootCheck,
                            pendingFeedback = "Root access required to apply ${mode.shortLabel} Hz"
                        )
                    }
                    return@launch
                }
                _uiState.update { it.copy(rootStatus = RootStatus.GRANTED) }
            }

            val applyResult = RefreshRateManager.applyMode(mode, hardLock)
            var finalResult = applyResult

            // Keep installed KSU boot module synchronized with the newly chosen lock rate.
            if (ksuEnabled && mode != DisplayMode.AUTO && applyResult.isSuccess) {
                RefreshRateManager.installKsuModule(mode, hardLock)
            }

            delay(250L)
            val (polledStatus, pollResult) = RefreshRateManager.pollActiveStatus()
            if (applyResult.stdout.isBlank() && applyResult.stderr.isBlank() && pollResult.stdout.isNotBlank()) {
                finalResult = applyResult.copy(stdout = pollResult.stdout)
            }

            val label = if (mode == DisplayMode.AUTO) "Auto (Variable)" else "${mode.shortLabel} Hz"
            val feedback = if (applyResult.isSuccess) {
                "Applied $label${if (hardLock) " · Hard Lock" else ""}"
            } else {
                "Failed to apply $label (exit ${applyResult.exitCode})"
            }

            _uiState.update {
                it.copy(
                    isExecuting = false,
                    activeStatus = polledStatus,
                    lastResult = finalResult,
                    pendingFeedback = feedback
                )
            }
        }
    }

    fun toggleHardLock(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HARD_LOCK, enabled).apply()
        val currentMode = _uiState.value.selectedMode
        val ksuEnabled = _uiState.value.ksuModuleEnabled

        _uiState.update { it.copy(hardLockEnabled = enabled) }

        if (_uiState.value.rootStatus == RootStatus.GRANTED && currentMode != DisplayMode.AUTO) {
            viewModelScope.launch {
                _uiState.update { it.copy(isExecuting = true) }
                val result = RefreshRateManager.applyMode(currentMode, enabled)
                if (ksuEnabled && result.isSuccess) {
                    RefreshRateManager.installKsuModule(currentMode, enabled)
                }
                delay(200L)
                val (polledStatus, _) = RefreshRateManager.pollActiveStatus()
                _uiState.update {
                    it.copy(
                        isExecuting = false,
                        activeStatus = polledStatus,
                        lastResult = result,
                        pendingFeedback = if (enabled) {
                            "Hard Lock enabled for ${currentMode.shortLabel} Hz"
                        } else {
                            "Switched to Quick SurfaceFlinger mode"
                        }
                    )
                }
            }
        }
    }

    fun toggleKsuModule(enabled: Boolean) {
        if (_uiState.value.isExecuting) return
        val currentMode = _uiState.value.selectedMode
        val hardLock = _uiState.value.hardLockEnabled

        viewModelScope.launch {
            if (_uiState.value.rootStatus != RootStatus.GRANTED) {
                _uiState.update {
                    it.copy(pendingFeedback = "Root access required to manage KernelSU modules")
                }
                return@launch
            }

            _uiState.update { it.copy(isExecuting = true) }
            val result = if (enabled) {
                val target = if (currentMode == DisplayMode.AUTO) DisplayMode.HZ_120 else currentMode
                RefreshRateManager.installKsuModule(target, hardLock)
            } else {
                RefreshRateManager.removeKsuModule()
            }

            val actuallyInstalled = if (result.isSuccess) {
                enabled
            } else {
                RefreshRateManager.checkKsuModuleInstalled()
            }

            val resolvedHz = if (currentMode == DisplayMode.AUTO) 120 else currentMode.hz
            _uiState.update {
                it.copy(
                    isExecuting = false,
                    ksuModuleEnabled = actuallyInstalled,
                    lastResult = result,
                    pendingFeedback = when {
                        !result.isSuccess -> "KSU module action failed (exit ${result.exitCode})"
                        enabled -> "KSU module saved (${resolvedHz} Hz on boot)"
                        else -> "KSU boot module removed"
                    }
                )
            }
        }
    }

    fun toggleConsoleExpanded() {
        _uiState.update { it.copy(consoleExpanded = !it.consoleExpanded) }
    }

    fun clearConsole() {
        _uiState.update { it.copy(lastResult = null) }
    }

    fun consumeFeedback() {
        _uiState.update { it.copy(pendingFeedback = null) }
    }

    private companion object {
        const val PREFS_NAME = "refresh_lock_prefs"
        const val KEY_HARD_LOCK = "hard_lock_enabled"
        const val KEY_LAST_MODE_ID = "last_mode_id"
    }
}
