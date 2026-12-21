package com.example

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.BufferedReader
import java.io.InputStreamReader

/**
 * Structured output returned by a root shell command execution.
 */
data class ShellResult(
    val command: String,
    val exitCode: Int,
    val stdout: String,
    val stderr: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val timedOut: Boolean = false
) {
    val isSuccess: Boolean get() = exitCode == 0 && !timedOut

    val combinedOutput: String
        get() = buildString {
            if (stdout.isNotBlank()) append(stdout.trim())
            if (stderr.isNotBlank()) {
                if (isNotEmpty()) append("\n")
                append("[stderr] ").append(stderr.trim())
            }
            if (timedOut) {
                if (isNotEmpty()) append("\n")
                append("[timeout] Command exceeded timeout limit.")
            }
        }
}

/**
 * Executes privileged commands via `su -c` asynchronously on [Dispatchers.IO].
 * Reads stdout and stderr concurrently with a bounded timeout to avoid deadlocks.
 */
object ShellHelper {

    private const val DEFAULT_TIMEOUT_MS = 10_000L

    suspend fun checkRootAccess(): ShellResult = execute("id", timeoutMs = 6_000L)

    fun hasRootUid(result: ShellResult): Boolean =
        result.isSuccess && result.stdout.contains("uid=0")

    suspend fun execute(
        command: String,
        timeoutMs: Long = DEFAULT_TIMEOUT_MS
    ): ShellResult = withContext(Dispatchers.IO) {
        var process: Process? = null
        try {
            process = ProcessBuilder("su", "-c", command)
                .redirectErrorStream(false)
                .start()

            val activeProcess = process
            val outcome = withTimeoutOrNull(timeoutMs) {
                coroutineScope {
                    val stdoutDeferred = async {
                        BufferedReader(InputStreamReader(activeProcess.inputStream)).use {
                            it.readText()
                        }
                    }
                    val stderrDeferred = async {
                        BufferedReader(InputStreamReader(activeProcess.errorStream)).use {
                            it.readText()
                        }
                    }
                    val exitCode = activeProcess.waitFor()
                    Triple(exitCode, stdoutDeferred.await(), stderrDeferred.await())
                }
            }

            if (outcome == null) {
                activeProcess.destroyForcibly()
                ShellResult(
                    command = command,
                    exitCode = -1,
                    stdout = "",
                    stderr = "Root shell timed out after ${timeoutMs / 1000}s.",
                    timedOut = true
                )
            } else {
                ShellResult(
                    command = command,
                    exitCode = outcome.first,
                    stdout = outcome.second.trim(),
                    stderr = outcome.third.trim()
                )
            }
        } catch (e: Exception) {
            process?.destroyForcibly()
            ShellResult(
                command = command,
                exitCode = -1,
                stdout = "",
                stderr = e.message ?: e.javaClass.simpleName
            )
        }
    }

    /**
     * Runs multiple shell statements in a single `su -c` session and returns
     * a unified [ShellResult] whose displayed command shows each line verbatim.
     */
    suspend fun executeScript(
        lines: List<String>,
        displayCommand: String = lines.joinToString("\n"),
        timeoutMs: Long = 12_000L
    ): ShellResult {
        val script = lines.joinToString("\n")
        val raw = execute(script, timeoutMs = timeoutMs)
        return raw.copy(command = displayCommand)
    }
}
