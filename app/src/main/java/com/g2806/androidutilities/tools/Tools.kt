package com.g2806.androidutilities.tools

import android.content.Context
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.g2806.androidutilities.Load
import com.g2806.androidutilities.apps.saveFile
import com.g2806.androidutilities.core.Cleanup
import com.g2806.androidutilities.core.DeviceFacts
import com.g2806.androidutilities.core.InstalledApp
import com.g2806.androidutilities.core.LogFilter
import com.g2806.androidutilities.core.LogLine
import com.g2806.androidutilities.core.Logcat
import com.g2806.androidutilities.core.Recording
import com.g2806.androidutilities.link.CommandFailed
import com.g2806.androidutilities.link.Problem
import com.g2806.androidutilities.link.Shell
import com.g2806.androidutilities.link.problemOf
import java.io.IOException
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

/** The utilities of one phone, this one or the other: they only need its [shell]. */
class Tools(private val context: Context, val shell: Shell, private val scope: CoroutineScope, private val fail: (Problem) -> Unit) {

    private fun act(block: suspend () -> Unit) = scope.launch {
        try {
            block()
        } catch (e: Exception) {
            if (e is CancellationException && e !is TimeoutCancellationException) throw e
            Log.w("Tools", "Failed", e)
            fail(problemOf(e))
        }
    }

    private suspend fun <T> load(set: (Load<T>) -> Unit, block: suspend () -> T) {
        try {
            set(Load.Ready(withTimeout(45_000) { block() }))
        } catch (e: Exception) {
            if (e is CancellationException && e !is TimeoutCancellationException) throw e
            Log.w("Tools", "Reading failed", e)
            set(Load.Failed(problemOf(e)))
        }
    }

    // ---- About the phone

    var facts by mutableStateOf<Load<DeviceFacts>>(Load.Loading)
        private set

    /** Reads it, and again every five seconds until cancelled. */
    suspend fun followFacts() {
        while (true) {
            load({ facts = it }) { DeviceFacts.parse(shell.run(DeviceFacts.COMMAND)) }
            delay(5_000)
        }
    }

    // ---- Cleanup

    var cleanup by mutableStateOf<Load<Cleanup.Report>>(Load.Loading)
        private set

    /** The packages being changed. */
    var working by mutableStateOf<Set<String>>(emptySet())
        private set
    var trimming by mutableStateOf(false)
        private set

    /** The bytes that clearing the caches freed. */
    var freed by mutableStateOf<Long?>(null)

    fun loadCleanup(quiet: Boolean = false) {
        if (!quiet) cleanup = Load.Loading
        scope.launch { load({ cleanup = it }) { Cleanup.parse(shell.run(Cleanup.COMMAND)) } }
    }

    fun setEnabled(app: InstalledApp, on: Boolean) = change(app) {
        val out = shell.run(if (on) Cleanup.enableCommand(app.packageName) else Cleanup.disableCommand(app.packageName))
        if (!Cleanup.stateChanged(out)) throw CommandFailed(out.trim())
    }

    fun uninstall(app: InstalledApp) = change(app) {
        val out = shell.run("pm uninstall --user 0 ${app.packageName}")
        if ("Success" !in out) throw CommandFailed(out.trim())
    }

    private fun change(app: InstalledApp, block: suspend () -> Unit) = act {
        working += app.packageName
        try {
            block()
            cleanup = Load.Ready(withTimeout(45_000) { Cleanup.parse(shell.run(Cleanup.COMMAND)) })
        } finally {
            working -= app.packageName
        }
    }

    /** Asks Android to clear every app's cache, and says what that gave: the caches in use stay. */
    fun trimCaches() = act {
        trimming = true
        try {
            suspend fun free() = DeviceFacts.parse(shell.run(DeviceFacts.COMMAND)).storageFree ?: 0
            val before = free()
            // It clears until this much is free, which never is, and then complains that it could not.
            withTimeout(180_000) { shell.stream("pm trim-caches 999999999999") { it.readBytes() } }
            freed = (free() - before).coerceAtLeast(0)
            loadCleanup(quiet = true)
        } finally {
            trimming = false
        }
    }

    // ---- The log

    var log by mutableStateOf<List<LogLine>>(emptyList())
        private set
    var logPaused by mutableStateOf(false)
    var logFilter by mutableStateOf(LogFilter())

    /** The app the log is limited to. */
    var logApp by mutableStateOf<String?>(null)
        private set
    var logProblem by mutableStateOf<Problem?>(null)
        private set
    private val lines = ArrayDeque<LogLine>()

    /** Follows the log until cancelled; on a cut it says so and tries again. */
    suspend fun followLog() {
        while (true) {
            try {
                synchronized(lines) { lines.clear() }
                kotlinx.coroutines.coroutineScope {
                    val show = launch {
                        while (true) {
                            if (!logPaused) log = synchronized(lines) { lines.toList() }
                            delay(300)
                        }
                    }
                    shell.stream(Logcat.command()) { input ->
                        var id = 0L
                        input.bufferedReader().forEachLine { text ->
                            val line = Logcat.parse(text, id++) ?: return@forEachLine
                            synchronized(lines) {
                                lines += line
                                if (lines.size > KEPT_LINES) lines.removeFirst()
                            }
                            if (id == 1L) logProblem = null
                        }
                    }
                    show.cancel()
                }
                logProblem = problemOf(IOException("logcat"))
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                logProblem = problemOf(e)
            }
            delay(3_000)
        }
    }

    fun limitLog(packageName: String?) = act {
        if (packageName == null) {
            logApp = null
            logFilter = logFilter.copy(uid = null)
        } else {
            val uid = Logcat.parseUid(shell.run(Logcat.uidCommand(packageName)), packageName) ?: throw CommandFailed(packageName)
            logApp = packageName
            logFilter = logFilter.copy(uid = uid)
        }
    }

    fun clearLog() = act {
        shell.run(Logcat.CLEAR)
        synchronized(lines) { lines.clear() }
        log = emptyList()
    }

    // ---- Recording

    sealed interface Record {
        data object Off : Record
        data object Starting : Record
        data class On(val since: Long) : Record
        data object Saving : Record
        data class Saved(val name: String) : Record
    }

    var record by mutableStateOf<Record>(Record.Off)
    private var recordPid: Int? = null
    private var recording: Job? = null

    fun startRecording(deviceName: String) {
        if (recording?.isActive == true) return
        record = Record.Starting
        recording = act {
            val path = Recording.path(Random.nextInt())
            try {
                val output = StringBuilder()
                shell.stream(Recording.command(path)) { input ->
                    input.bufferedReader().forEachLine { line ->
                        val pid = Recording.pid(line)
                        if (pid != null) {
                            recordPid = pid
                            record = Record.On(System.currentTimeMillis())
                        } else output.appendLine(line)
                    }
                }
                record = Record.Saving
                val size = shell.run("stat -c %s $path").trim().toLongOrNull() ?: 0
                if (size == 0L) throw CommandFailed(output.toString().trim())
                val name = "${deviceName.replace(Regex("[\\\\/:*?\"<>|]"), "_")} ${LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH.mm.ss"))}.mp4"
                shell.stream("cat $path") { input -> context.saveFile(name, "video/mp4") { out -> if (input.copyTo(out) != size) throw IOException(name) } }
                record = Record.Saved(name)
            } finally {
                val pid = recordPid.takeIf { record is Record.On }
                recordPid = null
                if (record !is Record.Saved) record = Record.Off
                // Also when this page was left half way: nothing goes on recording over there.
                withContext(NonCancellable) {
                    runCatching { withTimeout(8_000) { shell.run((if (pid != null) "${Recording.stopCommand(pid)}; sleep 1; " else "") + "rm -f $path") } }
                }
            }
        }
    }

    fun stopRecording() = act {
        val pid = recordPid ?: return@act
        record = Record.Saving
        shell.run(Recording.stopCommand(pid))
    }

    private companion object {
        const val KEPT_LINES = 5_000
    }
}
