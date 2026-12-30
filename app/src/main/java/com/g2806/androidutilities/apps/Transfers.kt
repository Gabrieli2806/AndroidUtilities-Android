package com.g2806.androidutilities.apps

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.util.Log
import android.webkit.MimeTypeMap
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import com.flyfishxu.kadb.Kadb
import com.g2806.androidutilities.App
import com.g2806.androidutilities.R
import com.g2806.androidutilities.core.Address
import com.g2806.androidutilities.core.DeviceFiles
import com.g2806.androidutilities.core.InstallProblem
import com.g2806.androidutilities.core.Installs
import com.g2806.androidutilities.core.RemoteApps
import com.g2806.androidutilities.core.briefAnswer
import com.g2806.androidutilities.core.shellQuote
import com.g2806.androidutilities.link.Adb
import com.g2806.androidutilities.link.Problem
import com.g2806.androidutilities.link.problemOf
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okio.Buffer
import okio.ForwardingSource
import okio.source

/** An app or a file on its way from one device to the other. */
data class Transfer(
    val id: Int,
    val name: String,
    /** The other device's name. */
    val device: String,
    val kind: Kind,
    val done: Long = 0,
    val total: Long = 0,
    val state: State = State.Waiting,
) {
    enum class Kind { SEND, BRING, SAVE, SEND_FILE, BRING_FILE }

    sealed interface State {
        data object Waiting : State
        data object Copying : State
        data object Installing : State

        /** Android wants the person's yes: [intent] opens its dialog. */
        data class Confirm(val intent: Intent) : State
        data object Done : State
        /** Refused by Android ([refused]), or something else ([problem]). */
        data class Failed(val refused: InstallRefused?, val problem: Problem) : State
    }

    /** The sentence with its name and the other device. */
    val text get() = when (kind) {
        Kind.SEND, Kind.SEND_FILE -> R.string.transfer_to
        Kind.BRING, Kind.BRING_FILE -> R.string.transfer_from
        Kind.SAVE -> R.string.transfer_save
    }

    val active get() = state !is State.Done && state !is State.Failed
}

/** Android refused the app; [output] is its answer. */
class InstallRefused(val problem: InstallProblem, output: String) : IOException(output)

/** Sends apps and files to the other device and brings them from it, one after another. */
class Transfers(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val turn = Mutex()
    private val jobs = ConcurrentHashMap<Int, Job>()
    private val answers = ConcurrentHashMap<Int, CompletableDeferred<Pair<Int, String>>>()
    private val list = MutableStateFlow<List<Transfer>>(emptyList())
    private var lastId = 0

    val items: StateFlow<List<Transfer>> = list.asStateFlow()

    /** Goes up each time an app got to its place, so the lists are read again. */
    val arrivals: StateFlow<Int> get() = arrived
    private val arrived = MutableStateFlow(0)

    /** The same for the files sent to the other device. */
    val filesSent: StateFlow<Int> get() = sent
    private val sent = MutableStateFlow(0)

    fun send(app: LocalApp, device: String, to: suspend () -> Address) = start(Transfer(nextId(), app.name, device, Transfer.Kind.SEND)) { id ->
        sendParts(id, LocalApps(context).parts(app.packageName), to())
    }

    fun sendFile(uri: Uri, name: String, device: String, to: suspend () -> Address) = start(Transfer(nextId(), name, device, Transfer.Kind.SEND)) { id ->
        val picked = withContext(Dispatchers.IO) { context.contentResolver.picked(uri, context.cacheDir) }
        try { sendParts(id, picked.parts, to()) } finally { picked.copy?.delete() }
    }

    /** Saves an app of this phone in Download. */
    fun save(app: LocalApp) = start(Transfer(nextId(), app.name, "", Transfer.Kind.SAVE)) { id ->
        val parts = LocalApps(context).parts(app.packageName)
        val version = context.packageManager.getPackageInfo(app.packageName, 0).versionName.orEmpty()
        val progress = Progress(id, parts.sumOf { it.size })
        withContext(Dispatchers.IO) {
            context.saveApk(app.name, version, parts.map { it.name to it.size }) { i, out ->
                parts[i].open().use { input ->
                    copy(input, out, parts[i].size, progress) { ensureActive() }
                }
            }
        }
    }

    /** Saves an app of the other phone in this one's Download. */
    fun saveFrom(name: String, packageName: String, device: String, from: suspend () -> Address) = start(Transfer(nextId(), name, device, Transfer.Kind.SAVE)) { id ->
        val address = from()
        val parts = partsOf(packageName, address)
        val version = runCatching { Adb.shell(address, "dumpsys package $packageName | grep -m1 versionName=") }.getOrDefault("").trim().substringAfter("versionName=", "")
        val progress = Progress(id, parts.sumOf { it.size })
        Adb.use(address) { adb ->
            context.saveApk(name, version, parts.map { it.fileName to it.size }) { i, out ->
                adb.open("exec:cat ${shellQuote(parts[i].path)}").use { copy(it.source.inputStream(), out, parts[i].size, progress) }
            }
        }
    }

    fun fetch(name: String, packageName: String, device: String, from: suspend () -> Address) = start(Transfer(nextId(), name, device, Transfer.Kind.BRING)) { id ->
        fetchApp(id, packageName, from())
    }

    /** Puts a file of this phone in a folder of the other one, under another name when its own is taken. */
    fun sendTo(uri: Uri, folder: String, device: String, to: suspend () -> Address) {
        val (name, size) = context.contentResolver.nameAndSize(uri)
        start(Transfer(nextId(), name, device, Transfer.Kind.SEND_FILE)) { id ->
            val address = to()
            val progress = Progress(id, size.coerceAtLeast(0))
            val part = DeviceFiles.partPath(folder, Random.nextInt())
            var named = false
            try {
                Adb.use(address) { adb ->
                    val input = context.contentResolver.openInputStream(uri) ?: throw IOException(name)
                    var bytes = 0L
                    // The sync protocol says when the file is written, which a shell's `cat` does not.
                    input.use {
                        val counted = object : ForwardingSource(it.source()) {
                            // Fills what is asked for: a stream gives 8 KB at a time, and each piece would travel as a packet of its own.
                            override fun read(sink: Buffer, byteCount: Long): Long {
                                var got = 0L
                                while (got < byteCount) {
                                    val n = super.read(sink, byteCount - got)
                                    if (n < 0) break
                                    got += n
                                }
                                bytes += got
                                progress.add(got.toInt())
                                return if (got == 0L) -1 else got
                            }
                        }
                        adb.push(counted, part, 0b110_110_000, System.currentTimeMillis())
                    }
                    val r = adb.shell(DeviceFiles.nameCommand(part, bytes, folder, DeviceFiles.safeName(name)))
                    if (r.exitCode != 0) throw IOException(briefAnswer(r.allOutput).ifEmpty { name })
                    named = true
                }
            } finally {
                if (!named) withContext(NonCancellable) {
                    withTimeoutOrNull(8_000) { runCatching { Adb.shell(address, "rm -f ${shellQuote(part)}") } }
                }
            }
        }
    }

    /** Copies a file of the other phone to this one's Download. */
    fun bringFile(path: String, device: String, from: suspend () -> Address) {
        val name = path.substringAfterLast('/')
        start(Transfer(nextId(), name, device, Transfer.Kind.BRING_FILE)) { id ->
            val address = from()
            val size = Adb.shell(address, "stat -L -c %s ${shellQuote(path)}").trim().toLongOrNull() ?: throw IOException(name)
            val progress = Progress(id, size)
            Adb.use(address) { adb ->
                val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase()) ?: "application/octet-stream"
                context.saveFile(DeviceFiles.safeName(name), mime, place = Environment.DIRECTORY_DOWNLOADS) { out ->
                    adb.open("exec:cat ${shellQuote(path)}").use { copy(it.source.inputStream(), out, size, progress) }
                }
            }
        }
    }

    fun cancel(id: Int) { jobs[id]?.cancel() }

    /** Takes a finished one off the list. */
    fun dismiss(id: Int) = list.update { l -> l.filterNot { it.id == id && !it.active } }

    @Synchronized private fun nextId() = ++lastId

    private fun change(id: Int, f: (Transfer) -> Transfer) = list.update { l -> l.map { if (it.id == id) f(it) else it } }

    private fun start(t: Transfer, work: suspend (Int) -> Unit) {
        list.update { it + t }
        ContextCompat.startForegroundService(context, Intent(context, TransferService::class.java))
        val job = scope.launch {
            try {
                turn.withLock { work(t.id) }
                change(t.id) { it.copy(state = Transfer.State.Done) }
                when (t.kind) {
                    Transfer.Kind.SEND_FILE -> sent.update { it + 1 }
                    Transfer.Kind.BRING_FILE -> Unit
                    else -> arrived.update { it + 1 }
                }
                scope.launch {
                    delay(DONE_SHOWN_MS)
                    dismiss(t.id)
                }
            } catch (e: CancellationException) {
                list.update { l -> l.filterNot { it.id == t.id } }
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "${t.name}: ${e.message}", e)
                change(t.id) { it.copy(state = Transfer.State.Failed(e as? InstallRefused, problemOf(e))) }
            }
        }
        jobs[t.id] = job
        job.invokeOnCompletion { jobs.remove(t.id) }
    }

    /** Reports the bytes copied, not more than ten times a second. */
    private inner class Progress(val id: Int, val total: Long) {
        private var done = 0L
        private var shown = 0L

        init { change(id) { it.copy(state = Transfer.State.Copying, total = total) } }

        fun add(n: Int) {
            done += n
            val now = System.nanoTime()
            if (done < total && now - shown < 100_000_000) return
            shown = now
            change(id) { it.copy(done = done) }
        }
    }

    private suspend fun partsOf(packageName: String, from: Address) =
        RemoteApps.parseParts(Adb.shell(from, RemoteApps.partsCommand(packageName))).ifEmpty { throw IOException("$packageName: no APK") }

    /** Copies exactly [size] bytes, or throws. */
    private fun copy(input: InputStream, out: OutputStream, size: Long, progress: Progress, check: () -> Unit = {}) {
        val buffer = ByteArray(BUFFER)
        var left = size
        while (left > 0) {
            check()
            val n = input.read(buffer, 0, minOf(left, buffer.size.toLong()).toInt())
            if (n < 0) throw IOException("$left bytes missing")
            out.write(buffer, 0, n)
            left -= n
            progress.add(n)
        }
    }

    // ---- To the other device: an install session of its `pm`, fed over adb.

    private suspend fun sendParts(id: Int, parts: List<Part>, to: Address) {
        val total = parts.sumOf { it.size }
        val progress = Progress(id, total)
        var session: Int? = null
        var committed = false
        try {
            Adb.use(to) { adb ->
                val created = adb.shell("pm install-create -r --user current -S $total").allOutput
                val s = Installs.sessionId(created) ?: throw refused(created)
                session = s
                parts.forEachIndexed { i, part -> adb.write(s, "$i-${part.name}", part, progress) }
                change(id) { it.copy(state = Transfer.State.Installing) }
                val result = adb.shell("pm install-commit $s").allOutput
                committed = true
                if (!Installs.succeeded(result)) throw refused(result)
            }
        } finally {
            val s = session
            if (s != null && !committed) withContext(NonCancellable) {
                withTimeoutOrNull(8_000) { runCatching { Adb.shell(to, "pm install-abandon $s") } }
            }
        }
    }

    private fun Kadb.write(session: Int, name: String, part: Part, progress: Progress) {
        open("exec:cmd package install-write -S ${part.size} $session ${shellQuote(name)} -").use { stream ->
            val sent = runCatching {
                part.open().use { input ->
                    val buffer = ByteArray(BUFFER)
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        stream.sink.write(buffer, 0, n)
                        progress.add(n)
                    }
                    stream.sink.flush()
                }
            }
            // When it stops half way (a full device), its answer says more than the broken stream.
            val answer = runCatching { stream.source.readUtf8() }.getOrDefault("")
            if (Installs.succeeded(answer)) return
            if (answer.isNotBlank()) throw refused(answer)
            throw sent.exceptionOrNull() ?: IOException("The device closed the connection.")
        }
    }

    private fun refused(output: String) = InstallRefused(Installs.problem(output), Installs.code(output))

    // ---- To this phone: Android's own installer, which asks the person.

    private suspend fun fetchApp(id: Int, packageName: String, from: Address) {
        val parts = partsOf(packageName, from)
        val installer = context.packageManager.packageInstaller
        val progress = Progress(id, parts.sumOf { it.size })
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(packageName)
            setSize(progress.total)
        }
        val session = installer.createSession(params)
        var finished = false
        try {
            Adb.use(from) { adb ->
                installer.openSession(session).use { s ->
                    parts.forEach { part ->
                        s.openWrite(part.fileName, 0, part.size).use { out ->
                            adb.open("exec:cat ${shellQuote(part.path)}").use { copy(it.source.inputStream(), out, part.size, progress) }
                            s.fsync(out)
                        }
                    }
                }
            }
            change(id) { it.copy(state = Transfer.State.Installing) }
            val answer = CompletableDeferred<Pair<Int, String>>().also { answers[id] = it }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
            val report = PendingIntent.getBroadcast(context, id, Intent(context, InstallReceiver::class.java).putExtra(InstallReceiver.ID, id), flags)
            installer.openSession(session).use { it.commit(report.intentSender) }
            val (status, message) = answer.await()
            finished = true
            when (status) {
                PackageInstaller.STATUS_SUCCESS -> Unit
                // The person said no in Android's dialog.
                PackageInstaller.STATUS_FAILURE_ABORTED -> throw CancellationException("Declined")
                else -> throw refused(message)
            }
        } finally {
            answers.remove(id)
            if (!finished) runCatching { installer.abandonSession(session) }
        }
    }

    /** What Android's installer says about the session of transfer [id]. */
    internal fun onInstallStatus(id: Int, status: Int, message: String, confirm: Intent?) {
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            if (confirm != null) change(id) { it.copy(state = Transfer.State.Confirm(confirm)) }
        } else {
            answers[id]?.complete(status to message)
        }
    }

    private companion object {
        const val TAG = "Transfers"
        const val BUFFER = 256 * 1024

        /** An installed app says so for this long; one that failed stays until it is dismissed. */
        const val DONE_SHOWN_MS = 8_000L
    }
}

class InstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        (context.applicationContext as App).transfers.onInstallStatus(
            intent.getIntExtra(ID, 0),
            intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE),
            intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty(),
            IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java),
        )
    }

    companion object { const val ID = "transfer" }
}
