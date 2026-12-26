package com.example

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.Locale

/**
 * Foreground service implementing true Variable Hz with instant touch sync.
 *
 * Uses a persistent interactive `su` pipe so switching SurfaceFlinger between
 * [VariableHzConfig.highMode] (on touch/input) and [VariableHzConfig.lowMode]
 * (after idle timeout) happens in milliseconds without spawning new processes.
 *
 * Input detection uses rooted `getevent -l` on the touchscreen node as the primary
 * zero-latency source, with an optional 1x1 transparent overlay `FLAG_WATCH_OUTSIDE_TOUCH`
 * watcher as fallback when overlay permission is granted.
 */
class VariableHzService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val shellWriteMutex = Mutex()

    private var config: VariableHzConfig = VariableHzConfig()
    private var hardLockEnabled: Boolean = false
    private var isScreenOn: Boolean = true
    private var currentMode: DisplayMode? = null
    private var idleJob: Job? = null
    private var inputMonitorJob: Job? = null
    private var lastTouchUpdateMs: Long = 0L

    private var persistentSuProcess: Process? = null
    private var persistentSuWriter: BufferedWriter? = null
    private var getEventProcess: Process? = null
    private var overlayWatcherView: View? = null
    private var screenReceiverRegistered: Boolean = false

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    isScreenOn = false
                    idleJob?.cancel()
                    VariableHzController.updateRuntime {
                        it.copy(phase = VariableHzPhase.SCREEN_OFF)
                    }
                    updateNotification(currentMode ?: config.lowMode, VariableHzPhase.SCREEN_OFF)
                }

                Intent.ACTION_SCREEN_ON -> {
                    isScreenOn = true
                    onInputDetected(fromTouch = true)
                }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        config = VariableHzController.loadConfig(this)

        val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
        isScreenOn = powerManager?.isInteractive ?: true

        registerScreenReceiver()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                val restoreAuto = intent.getBooleanExtra(EXTRA_RESTORE_AUTO, false)
                VariableHzController.setServicePreferredEnabled(this, false)
                serviceScope.launch {
                    if (restoreAuto) {
                        RefreshRateManager.applyMode(DisplayMode.AUTO, hardLockEnabled)
                    }
                    stopSelf()
                }
                return START_NOT_STICKY
            }

            ACTION_UPDATE_CONFIG -> {
                config = VariableHzController.loadConfig(this)
                hardLockEnabled = intent.getBooleanExtra(EXTRA_HARD_LOCK, hardLockEnabled)
                serviceScope.launch {
                    applyBaseOverridesIfHardLocked()
                    onInputDetected(fromTouch = true)
                }
                return START_STICKY
            }

            else -> {
                config = VariableHzController.loadConfig(this)
                hardLockEnabled = intent?.getBooleanExtra(EXTRA_HARD_LOCK, false) ?: false
                VariableHzController.setServicePreferredEnabled(this, true)

                val initialNotification = buildNotification(
                    mode = config.highMode,
                    phase = if (isScreenOn) VariableHzPhase.TOUCH_ACTIVE else VariableHzPhase.SCREEN_OFF
                )
                startForegroundSafely(initialNotification)

                VariableHzController.updateRuntime {
                    it.copy(
                        isRunning = true,
                        phase = if (isScreenOn) VariableHzPhase.TOUCH_ACTIVE else VariableHzPhase.SCREEN_OFF,
                        currentTargetMode = config.highMode
                    )
                }

                serviceScope.launch {
                    openPersistentSuShell()
                    applyBaseOverridesIfHardLocked()
                    if (isScreenOn) {
                        switchModeInstant(config.highMode, VariableHzPhase.TOUCH_ACTIVE)
                        scheduleIdleDrop()
                    }
                    startInputMonitoring()
                }
                return START_STICKY
            }
        }
    }

    override fun onDestroy() {
        idleJob?.cancel()
        inputMonitorJob?.cancel()
        unregisterScreenReceiver()
        removeOverlayTouchWatcher()
        closeProcesses()
        VariableHzController.resetRuntime()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startForegroundSafely(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun registerScreenReceiver() {
        if (screenReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        ContextCompat.registerReceiver(
            this,
            screenReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        screenReceiverRegistered = true
    }

    private fun unregisterScreenReceiver() {
        if (!screenReceiverRegistered) return
        runCatching { unregisterReceiver(screenReceiver) }
        screenReceiverRegistered = false
    }

    private suspend fun applyBaseOverridesIfHardLocked() {
        if (!hardLockEnabled) return
        val lowFps = config.lowMode.fpsLiteral ?: "45.0"
        val highFps = config.highMode.fpsLiteral ?: "120.0"
        val commands = listOf(
            "settings put system min_refresh_rate $lowFps",
            "settings put system peak_refresh_rate $highFps",
            "settings put system user_refresh_rate $highFps",
            "settings put secure refresh_rate_mode 2",
            "settings put system tran_refresh_rate_support 0",
            "cmd device_config put display_manager min_refresh_rate_default $lowFps",
            "cmd device_config put display_manager peak_refresh_rate_default $highFps",
            "cmd device_config set_sync_disabled_for_tests persistent"
        )
        ShellHelper.executeScript(
            lines = commands,
            displayCommand = "Variable Hz XOS 16 base range ($lowFps ↔ $highFps)"
        )
    }

    private suspend fun openPersistentSuShell() = withContext(Dispatchers.IO) {
        shellWriteMutex.withLock {
            if (persistentSuProcess != null && persistentSuWriter != null) return@withLock
            runCatching {
                val proc = ProcessBuilder("su")
                    .redirectErrorStream(true)
                    .start()
                persistentSuProcess = proc
                persistentSuWriter = BufferedWriter(OutputStreamWriter(proc.outputStream))
            }
        }
    }

    private suspend fun switchModeInstant(
        mode: DisplayMode,
        phase: VariableHzPhase
    ) {
        val changed = currentMode != mode
        currentMode = mode
        val cmd = RefreshRateManager.quickSwitchCommand(mode)

        var executedViaPipe = false
        if (changed) {
            withContext(Dispatchers.IO) {
                shellWriteMutex.withLock {
                    try {
                        val writer = persistentSuWriter
                        val proc = persistentSuProcess
                        if (writer != null && proc != null && proc.isAlive) {
                            writer.write(cmd)
                            writer.newLine()
                            writer.flush()
                            executedViaPipe = true
                        }
                    } catch (_: Exception) {
                        persistentSuWriter = null
                        persistentSuProcess = null
                    }
                }
            }
            if (!executedViaPipe) {
                val result = ShellHelper.execute(cmd, timeoutMs = 4_000L)
                VariableHzController.updateRuntime { it.copy(lastSwitchResult = result) }
                // Re-open pipe for subsequent low-latency switches.
                openPersistentSuShell()
            } else {
                VariableHzController.updateRuntime {
                    it.copy(
                        lastSwitchResult = ShellResult(
                            command = cmd,
                            exitCode = 0,
                            stdout = "Instant sync → ${mode.shortLabel} Hz (persistent su)",
                            stderr = ""
                        )
                    )
                }
            }
            updateNotification(mode, phase)
        }

        VariableHzController.updateRuntime {
            it.copy(
                isRunning = true,
                phase = phase,
                currentTargetMode = mode
            )
        }
    }

    private fun onInputDetected(fromTouch: Boolean) {
        if (!isScreenOn) return
        val now = System.currentTimeMillis()
        if (fromTouch) {
            lastTouchUpdateMs = now
            VariableHzController.updateRuntime { it.copy(lastTouchTimestampMs = now) }
        }

        if (currentMode != config.highMode) {
            serviceScope.launch {
                switchModeInstant(config.highMode, VariableHzPhase.TOUCH_ACTIVE)
            }
        }
        scheduleIdleDrop()
    }

    private fun scheduleIdleDrop() {
        idleJob?.cancel()
        idleJob = serviceScope.launch {
            delay(config.timeoutMs)
            if (isActive && isScreenOn) {
                switchModeInstant(config.lowMode, VariableHzPhase.IDLE_LOW)
            }
        }
    }

    private fun startInputMonitoring() {
        inputMonitorJob?.cancel()
        inputMonitorJob = serviceScope.launch(Dispatchers.IO) {
            val touchNode = discoverTouchscreenNode()
            val getEventCmd = if (touchNode != null) {
                "getevent -l $touchNode"
            } else {
                "getevent -l"
            }

            try {
                val proc = ProcessBuilder("su", "-c", getEventCmd)
                    .redirectErrorStream(true)
                    .start()
                getEventProcess = proc

                VariableHzController.updateRuntime {
                    it.copy(
                        detectorSource = InputDetectorSource.ROOT_GETEVENT,
                        detectorDetail = touchNode ?: "all input"
                    )
                }

                // Also attach lightweight overlay fallback only if getevent stream ends or is empty.
                var sawEvent = false
                BufferedReader(InputStreamReader(proc.inputStream)).use { reader ->
                    while (isActive) {
                        val line = reader.readLine() ?: break
                        if (!sawEvent) sawEvent = true
                        if (isRelevantTouchEvent(line)) {
                            onInputDetected(fromTouch = true)
                        }
                    }
                }

                if (!sawEvent && isActive) {
                    activateOverlayFallbackIfPermitted()
                }
            } catch (_: Exception) {
                activateOverlayFallbackIfPermitted()
            }
        }
    }

    private suspend fun discoverTouchscreenNode(): String? {
        val result = ShellHelper.execute("getevent -p", timeoutMs = 4_000L)
        if (!result.isSuccess || result.stdout.isBlank()) return null

        var currentDevice: String? = null
        var fallbackDevice: String? = null

        for (rawLine in result.stdout.lineSequence()) {
            val line = rawLine.trim()
            if (line.startsWith("add device")) {
                val colonIndex = line.indexOf(':')
                currentDevice = if (colonIndex >= 0) line.substring(colonIndex + 1).trim() else null
            } else if (currentDevice != null) {
                if (line.contains("0035") || line.contains("ABS_MT_POSITION_X") ||
                    line.contains("0039") || line.contains("ABS_MT_TRACKING_ID")
                ) {
                    return currentDevice
                }
                if (fallbackDevice == null &&
                    (line.contains("touch", ignoreCase = true) || line.contains("ts", ignoreCase = true))
                ) {
                    fallbackDevice = currentDevice
                }
            }
        }
        return fallbackDevice
    }

    private fun isRelevantTouchEvent(line: String): Boolean {
        if (line.contains("SYN_REPORT") || line.contains("SYN_MT_REPORT")) return false
        // Ignore pure finger-lift release marker so timeout begins cleanly after release.
        if (line.contains("ABS_MT_TRACKING_ID") && line.contains("ffffffff", ignoreCase = true)) {
            return false
        }
        return line.contains("ABS_MT_TRACKING_ID") ||
            line.contains("ABS_MT_POSITION_X") ||
            line.contains("ABS_MT_POSITION_Y") ||
            line.contains("BTN_TOUCH") ||
            line.contains("EV_ABS")
    }

    private fun activateOverlayFallbackIfPermitted() {
        if (!Settings.canDrawOverlays(this)) {
            VariableHzController.updateRuntime {
                it.copy(
                    detectorSource = InputDetectorSource.STANDBY,
                    detectorDetail = "Grant overlay or root"
                )
            }
            return
        }
        serviceScope.launch(Dispatchers.Main) {
            attachOverlayTouchWatcher()
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachOverlayTouchWatcher() {
        if (overlayWatcherView != null || !Settings.canDrawOverlays(this)) return
        val windowManager = getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return

        val view = View(this).apply {
            setOnTouchListener { _, event ->
                if (event.action == MotionEvent.ACTION_OUTSIDE || event.action == MotionEvent.ACTION_DOWN) {
                    onInputDetected(fromTouch = true)
                }
                false
            }
        }

        val params = WindowManager.LayoutParams(
            1,
            1,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = 0
            alpha = 0f
        }

        runCatching {
            windowManager.addView(view, params)
            overlayWatcherView = view
            VariableHzController.updateRuntime {
                it.copy(
                    detectorSource = InputDetectorSource.OVERLAY_FALLBACK,
                    detectorDetail = "TYPE_APPLICATION_OVERLAY"
                )
            }
        }
    }

    private fun removeOverlayTouchWatcher() {
        val view = overlayWatcherView ?: return
        val windowManager = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        runCatching { windowManager?.removeView(view) }
        overlayWatcherView = null
    }

    private fun closeProcesses() {
        runCatching { getEventProcess?.destroyForcibly() }
        getEventProcess = null
        runCatching {
            persistentSuWriter?.write("exit\n")
            persistentSuWriter?.flush()
            persistentSuWriter?.close()
        }
        persistentSuWriter = null
        runCatching { persistentSuProcess?.destroyForcibly() }
        persistentSuProcess = null
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notif_channel_desc)
                setShowBadge(false)
            }
            manager?.createNotificationChannel(channel)
        }
    }

    private fun updateNotification(mode: DisplayMode, phase: VariableHzPhase) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        manager?.notify(NOTIFICATION_ID, buildNotification(mode, phase))
    }

    private fun buildNotification(mode: DisplayMode, phase: VariableHzPhase): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, VariableHzService::class.java).apply {
            action = ACTION_STOP
            putExtra(EXTRA_RESTORE_AUTO, true)
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val phaseLabel = when (phase) {
            VariableHzPhase.TOUCH_ACTIVE -> getString(R.string.notif_state_touch)
            VariableHzPhase.IDLE_LOW -> getString(R.string.notif_state_idle)
            VariableHzPhase.SCREEN_OFF -> getString(R.string.notif_state_screen_off)
            VariableHzPhase.STOPPED -> getString(R.string.variable_hz_state_off)
        }

        val hzValue = mode.hz ?: config.highMode.hz ?: 120
        val timeoutSeconds = config.timeoutMs / 1000.0
        val title = getString(R.string.notif_title_active, hzValue, phaseLabel)
        val text = String.format(
            Locale.US,
            getString(R.string.notif_text_range),
            config.lowMode.hz ?: 45,
            config.highMode.hz ?: 120,
            timeoutSeconds
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_smart_hz)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(contentPendingIntent)
            .addAction(0, getString(R.string.notif_action_stop), stopPendingIntent)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "variable_hz_channel"
        const val NOTIFICATION_ID = 1035
        const val ACTION_START = "com.example.action.VAR_HZ_START"
        const val ACTION_STOP = "com.example.action.VAR_HZ_STOP"
        const val ACTION_UPDATE_CONFIG = "com.example.action.VAR_HZ_UPDATE"
        const val EXTRA_HARD_LOCK = "extra_hard_lock"
        const val EXTRA_RESTORE_AUTO = "extra_restore_auto"

        fun start(context: Context, hardLock: Boolean) {
            val intent = Intent(context, VariableHzService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_HARD_LOCK, hardLock)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun updateConfig(context: Context, hardLock: Boolean) {
            val intent = Intent(context, VariableHzService::class.java).apply {
                action = ACTION_UPDATE_CONFIG
                putExtra(EXTRA_HARD_LOCK, hardLock)
            }
            context.startService(intent)
        }

        fun stop(context: Context, restoreAuto: Boolean) {
            val intent = Intent(context, VariableHzService::class.java).apply {
                action = ACTION_STOP
                putExtra(EXTRA_RESTORE_AUTO, restoreAuto)
            }
            context.startService(intent)
        }
    }
}
