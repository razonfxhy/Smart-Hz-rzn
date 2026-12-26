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
    val variableHzConfig: VariableHzConfig = VariableHzConfig(),
    val variableHzRuntime: VariableHzRuntimeState = VariableHzRuntimeState(),
    val permissionStatus: BackgroundPermissionStatus = BackgroundPermissionStatus(
        notificationsGranted = false,
        batteryUnrestricted = false,
        overlayGranted = false
    ),
    val isPolling: Boolean = false,
    val isExecuting: Boolean = false,
    val lastResult: ShellResult? = null,
    val consoleExpanded: Boolean = true,
    val pendingFeedback: String? = null
)

class RefreshLockViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext: Context = application.applicationContext
    private val prefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _uiState = MutableStateFlow(
        RefreshLockUiState(
            hardLockEnabled = prefs.getBoolean(KEY_HARD_LOCK, false),
            selectedMode = DisplayMode.fromModeId(prefs.getInt(KEY_LAST_MODE_ID, DisplayMode.AUTO.modeId))
                ?: DisplayMode.AUTO,
            variableHzConfig = VariableHzController.loadConfig(appContext),
            permissionStatus = BackgroundPermissionsHelper.checkStatus(appContext)
        )
    )
    val uiState: StateFlow<RefreshLockUiState> = _uiState.asStateFlow()

    init {
        observeVariableHzRuntime()
        initializeEnvironment()
    }

    private fun observeVariableHzRuntime() {
        viewModelScope.launch {
            VariableHzController.runtimeState.collect { runtime ->
                _uiState.update { current ->
                    val updatedActive = if (runtime.isRunning && runtime.currentTargetMode?.hz != null) {
                        ActiveDisplayStatus(
                            modeId = runtime.currentTargetMode.modeId,
                            detectedHz = runtime.currentTargetMode.hz,
                            exactFps = runtime.currentTargetMode.hz.toFloat(),
                            rawLine = "Variable Hz (${runtime.phase.name})"
                        )
                    } else {
                        current.activeStatus
                    }
                    current.copy(
                        variableHzRuntime = runtime,
                        activeStatus = updatedActive,
                        lastResult = runtime.lastSwitchResult ?: current.lastResult
                    )
                }
            }
        }
    }

    fun refreshPermissions() {
        _uiState.update {
            it.copy(permissionStatus = BackgroundPermissionsHelper.checkStatus(appContext))
        }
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

        // Stop Variable Hz service cleanly before locking a fixed mode or reverting to Auto.
        if (_uiState.value.variableHzRuntime.isRunning) {
            VariableHzService.stop(appContext, restoreAuto = false)
        }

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

    fun startVariableHz() {
        val config = _uiState.value.variableHzConfig
        VariableHzController.saveConfig(appContext, config)
        VariableHzService.start(appContext, hardLock = _uiState.value.hardLockEnabled)
        _uiState.update {
            it.copy(
                selectedMode = DisplayMode.AUTO,
                pendingFeedback = "Variable Hz active: ${config.lowMode.shortLabel}↔${config.highMode.shortLabel} Hz (${config.timeoutMs / 1000f}s)"
            )
        }
    }

    fun stopVariableHz(restoreAuto: Boolean = true) {
        VariableHzService.stop(appContext, restoreAuto = restoreAuto)
        _uiState.update {
            it.copy(pendingFeedback = "Variable Hz stopped")
        }
    }

    fun setVariableHighMode(highMode: DisplayMode) {
        val current = _uiState.value.variableHzConfig
        val updated = VariableHzController.normalizeRange(highMode, current.lowMode)
            .copy(timeoutMs = current.timeoutMs)
        applyVariableConfigUpdate(updated)
    }

    fun setVariableLowMode(lowMode: DisplayMode) {
        val current = _uiState.value.variableHzConfig
        val updated = VariableHzController.normalizeRange(current.highMode, lowMode)
            .copy(timeoutMs = current.timeoutMs)
        applyVariableConfigUpdate(updated)
    }

    fun setVariableTimeoutMs(timeoutMs: Long) {
        val current = _uiState.value.variableHzConfig
        val clamped = timeoutMs.coerceIn(
            VariableHzController.MIN_TIMEOUT_MS,
            VariableHzController.MAX_TIMEOUT_MS
        )
        applyVariableConfigUpdate(current.copy(timeoutMs = clamped))
    }

    private fun applyVariableConfigUpdate(updated: VariableHzConfig) {
        VariableHzController.saveConfig(appContext, updated)
        _uiState.update { it.copy(variableHzConfig = updated) }
        if (_uiState.value.variableHzRuntime.isRunning) {
            VariableHzService.updateConfig(appContext, hardLock = _uiState.value.hardLockEnabled)
        }
    }

    fun toggleHardLock(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HARD_LOCK, enabled).apply()
        val currentMode = _uiState.value.selectedMode
        val ksuEnabled = _uiState.value.ksuModuleEnabled

        _uiState.update { it.copy(hardLockEnabled = enabled) }

        if (_uiState.value.variableHzRuntime.isRunning) {
            VariableHzService.updateConfig(appContext, hardLock = enabled)
            return
        }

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
                val target = if (currentMode == DisplayMode.AUTO) {
                    _uiState.value.variableHzConfig.highMode
                } else {
                    currentMode
                }
                RefreshRateManager.installKsuModule(target, hardLock)
            } else {
                RefreshRateManager.removeKsuModule()
            }

            val actuallyInstalled = if (result.isSuccess) {
                enabled
            } else {
                RefreshRateManager.checkKsuModuleInstalled()
            }

            val resolvedHz = if (currentMode == DisplayMode.AUTO) {
                _uiState.value.variableHzConfig.highMode.hz
            } else {
                currentMode.hz
            }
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
