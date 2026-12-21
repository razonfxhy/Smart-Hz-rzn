package com.example

import androidx.annotation.StringRes

/**
 * Target SurfaceFlinger display modes mapped from `dumpsys display` (`mSfDisplayModes`)
 * on Infinix Smart 20 (X6840) / Android 16 / XOS 16.
 */
enum class DisplayMode(
    val modeId: Int,
    val hz: Int?,
    val fpsLiteral: String?,
    val shortLabel: String,
    @param:StringRes val subtitleRes: Int
) {
    HZ_45(
        modeId = 3,
        hz = 45,
        fpsLiteral = "45.0",
        shortLabel = "45",
        subtitleRes = R.string.mode_45_sub
    ),
    HZ_60(
        modeId = 2,
        hz = 60,
        fpsLiteral = "60.0",
        shortLabel = "60",
        subtitleRes = R.string.mode_60_sub
    ),
    HZ_90(
        modeId = 1,
        hz = 90,
        fpsLiteral = "90.0",
        shortLabel = "90",
        subtitleRes = R.string.mode_90_sub
    ),
    HZ_120(
        modeId = 0,
        hz = 120,
        fpsLiteral = "120.0",
        shortLabel = "120",
        subtitleRes = R.string.mode_120_sub
    ),
    AUTO(
        modeId = -1,
        hz = null,
        fpsLiteral = null,
        shortLabel = "Auto",
        subtitleRes = R.string.mode_auto_sub
    );

    companion object {
        val fixedModes: List<DisplayMode> = listOf(HZ_45, HZ_60, HZ_90, HZ_120)

        fun fromModeId(modeId: Int?): DisplayMode? =
            entries.firstOrNull { it.modeId == modeId }
    }
}

/**
 * Parsed hardware status reported by `dumpsys display | grep mActiveSfDisplayMode`.
 */
data class ActiveDisplayStatus(
    val modeId: Int?,
    val detectedHz: Int?,
    val exactFps: Float?,
    val rawLine: String
) {
    val activeMode: DisplayMode? get() = DisplayMode.fromModeId(modeId)
}

/**
 * Builds and executes RefreshLock shell commands for quick SurfaceFlinger switching,
 * full XOS 16 / Android 16 hard lock overrides, hardware polling, and KernelSU persistence.
 */
object RefreshRateManager {

    const val KSU_MODULE_DIR = "/data/adb/modules/xos16_120hz_lock"
    private const val KSU_MODULE_PROP = "$KSU_MODULE_DIR/module.prop"
    private const val KSU_SERVICE_SCRIPT = "$KSU_MODULE_DIR/service.sh"
    private const val POLL_COMMAND = "dumpsys display | grep mActiveSfDisplayMode"

    private val modeIdRegex = Regex("""\bid=(\d+)""")
    private val fpsRegex = Regex("""\bfps=([0-9]+(?:\.[0-9]+)?)""")
    private val vsyncRateRegex = Regex("""\bvsyncRate=([0-9]+(?:\.[0-9]+)?)""")

    fun quickSwitchCommand(mode: DisplayMode): String =
        "service call SurfaceFlinger 1035 i32 ${mode.modeId}"

    fun hardLockCommands(mode: DisplayMode): List<String> {
        if (mode == DisplayMode.AUTO) {
            return revertAutoCommands()
        }
        val fps = requireNotNull(mode.fpsLiteral) { "Fixed mode must define fpsLiteral" }
        val hzInt = requireNotNull(mode.hz) { "Fixed mode must define hz" }
        return listOf(
            "settings put system min_refresh_rate $fps",
            "settings put system peak_refresh_rate $fps",
            "settings put system user_refresh_rate $fps",
            "settings put secure refresh_rate_mode 2",
            "settings put system tran_refresh_rate_support 0",
            "settings put system last_tran_refresh_rate_mode $hzInt",
            "cmd device_config put display_manager peak_refresh_rate_default $fps",
            "cmd device_config put display_manager min_refresh_rate_default $fps",
            "cmd device_config put display_manager frame_rate_category_normal $fps",
            "cmd device_config put display_manager frame_rate_category_high $fps",
            "cmd device_config set_sync_disabled_for_tests persistent",
            "service call SurfaceFlinger 1035 i32 ${mode.modeId}"
        )
    }

    fun revertAutoCommands(): List<String> = listOf(
        "cmd device_config set_sync_disabled_for_tests none",
        "cmd device_config delete display_manager peak_refresh_rate_default",
        "cmd device_config delete display_manager min_refresh_rate_default",
        "cmd device_config delete display_manager frame_rate_category_normal",
        "cmd device_config delete display_manager frame_rate_category_high",
        "settings put system min_refresh_rate 60.0",
        "settings put system peak_refresh_rate 120.0",
        "settings delete system user_refresh_rate",
        "settings put secure refresh_rate_mode 0",
        "settings put system tran_refresh_rate_support 1",
        "service call SurfaceFlinger 1035 i32 -1"
    )

    suspend fun applyMode(mode: DisplayMode, hardLock: Boolean): ShellResult {
        return when {
            mode == DisplayMode.AUTO && hardLock ->
                ShellHelper.executeScript(revertAutoCommands())

            hardLock ->
                ShellHelper.executeScript(hardLockCommands(mode))

            else ->
                ShellHelper.execute(quickSwitchCommand(mode))
        }
    }

    suspend fun pollActiveStatus(): Pair<ActiveDisplayStatus, ShellResult> {
        val result = ShellHelper.execute(POLL_COMMAND)
        val parsed = parseActiveSfDisplayMode(result.stdout)
        return parsed to result
    }

    fun parseActiveSfDisplayMode(rawOutput: String): ActiveDisplayStatus {
        val cleanLine = rawOutput
            .lineSequence()
            .map { it.trim() }
            .firstOrNull { it.contains("mActiveSfDisplayMode") || it.contains("id=") }
            ?: rawOutput.trim()

        val modeId = modeIdRegex.find(cleanLine)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val exactFps = fpsRegex.find(cleanLine)?.groupValues?.getOrNull(1)?.toFloatOrNull()
            ?: vsyncRateRegex.find(cleanLine)?.groupValues?.getOrNull(1)?.toFloatOrNull()

        val mappedHz = when (modeId) {
            0 -> 120
            1 -> 90
            2 -> 60
            3 -> 45
            else -> exactFps?.let { Math.round(it) }
        }

        return ActiveDisplayStatus(
            modeId = modeId,
            detectedHz = mappedHz,
            exactFps = exactFps,
            rawLine = cleanLine
        )
    }

    suspend fun checkKsuModuleInstalled(): Boolean {
        val result = ShellHelper.execute("[ -f $KSU_SERVICE_SCRIPT ] && echo INSTALLED || echo ABSENT")
        return result.isSuccess && result.stdout.contains("INSTALLED")
    }

    suspend fun installKsuModule(targetMode: DisplayMode, hardLock: Boolean): ShellResult {
        val resolvedMode = if (targetMode == DisplayMode.AUTO) DisplayMode.HZ_120 else targetMode
        val hzLabel = resolvedMode.hz ?: 120
        val modeCommands = if (hardLock) {
            hardLockCommands(resolvedMode)
        } else {
            listOf(quickSwitchCommand(resolvedMode))
        }

        val modulePropContent = listOf(
            "id=xos16_120hz_lock",
            "name=Smart HZ RefreshLock ($hzLabel Hz)",
            "version=v1.0",
            "versionCode=1",
            "author=Smart HZ",
            "description=Applies ${hzLabel}Hz refresh rate lock (${if (hardLock) "Hard Lock" else "SurfaceFlinger"}) after boot completion."
        ).joinToString("\n")

        val serviceScriptContent = buildString {
            appendLine("#!/system/bin/sh")
            appendLine("while [ \"\$(getprop sys.boot_completed)\" != \"1\" ]; do")
            appendLine("  sleep 2")
            appendLine("done")
            appendLine("sleep 5")
            modeCommands.forEach { appendLine(it) }
        }.trimEnd()

        val installCommands = listOf(
            "mkdir -p $KSU_MODULE_DIR",
            "cat <<'EOF' > $KSU_MODULE_PROP\n$modulePropContent\nEOF",
            "cat <<'EOF' > $KSU_SERVICE_SCRIPT\n$serviceScriptContent\nEOF",
            "chmod 755 $KSU_SERVICE_SCRIPT",
            "chmod 644 $KSU_MODULE_PROP",
            "echo \"KSU module installed: ${hzLabel}Hz (${if (hardLock) "Hard Lock" else "Quick Switch"})\""
        )

        return ShellHelper.executeScript(
            lines = installCommands,
            displayCommand = "Install KSU Module ($KSU_MODULE_DIR) → ${hzLabel}Hz"
        )
    }

    suspend fun removeKsuModule(): ShellResult {
        return ShellHelper.executeScript(
            lines = listOf(
                "rm -rf $KSU_MODULE_DIR",
                "echo \"KSU module removed: $KSU_MODULE_DIR\""
            ),
            displayCommand = "rm -rf $KSU_MODULE_DIR"
        )
    }
}
