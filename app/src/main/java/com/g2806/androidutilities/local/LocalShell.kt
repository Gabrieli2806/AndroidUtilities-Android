package com.g2806.androidutilities.local

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.os.RemoteException
import com.g2806.androidutilities.BuildConfig
import com.g2806.androidutilities.link.CommandFailed
import com.g2806.androidutilities.link.Shell
import java.io.IOException
import java.io.InputStream
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import rikka.shizuku.Shizuku

enum class ShizukuState { NOT_INSTALLED, NOT_RUNNING, NOT_ALLOWED, READY }

/** The shell of this phone, through Shizuku: the same commands adb runs on another one, without a second phone. */
class LocalShell(private val context: Context) : Shell {
    private val _state = MutableStateFlow(ShizukuState.NOT_RUNNING)
    val state: StateFlow<ShizukuState> = _state

    private val binding = Mutex()
    private var service: IShellService? = null

    init {
        Shizuku.addBinderReceivedListenerSticky { refresh() }
        Shizuku.addBinderDeadListener { service = null; refresh() }
        Shizuku.addRequestPermissionResultListener { _, _ -> refresh() }
        refresh()
    }

    /** Read again when the page comes back: Shizuku says nothing when it is installed or its permission changes. */
    fun refresh() {
        _state.value = when {
            Shizuku.pingBinder() && !Shizuku.isPreV11() ->
                if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) ShizukuState.READY else ShizukuState.NOT_ALLOWED
            context.packageManager.getLaunchIntentForPackage(MANAGER) != null -> ShizukuState.NOT_RUNNING
            else -> ShizukuState.NOT_INSTALLED
        }
    }

    fun askPermission() = Shizuku.requestPermission(1)

    private suspend fun service(): IShellService = binding.withLock {
        service?.takeIf { it.asBinder().pingBinder() }?.let { return it }
        val connected = CompletableDeferred<IShellService>()
        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                if (binder != null && binder.pingBinder()) connected.complete(IShellService.Stub.asInterface(binder))
                else connected.completeExceptionally(IOException("Shizuku"))
            }

            override fun onServiceDisconnected(name: ComponentName?) { service = null }
        }
        val args = Shizuku.UserServiceArgs(ComponentName(context.packageName, ShellService::class.java.name))
            .daemon(false).processNameSuffix("shell").debuggable(BuildConfig.DEBUG).version(BuildConfig.VERSION_CODE)
        withContext(Dispatchers.Main) { Shizuku.bindUserService(args, connection) }
        withTimeout(10_000) { connected.await() }.also { service = it }
    }

    override suspend fun run(command: String): String {
        var exit = 0
        val output = stream(command, { exit = it }) { it.readBytes().decodeToString() }
        if (exit != 0) throw CommandFailed(output.trim().ifEmpty { "Exit code $exit" })
        return output
    }

    override suspend fun <T> stream(command: String, read: (InputStream) -> T): T = stream(command, {}, read)

    private suspend fun <T> stream(command: String, ended: (Int) -> Unit, read: (InputStream) -> T): T {
        val shell = service()
        val (input, output) = ParcelFileDescriptor.createPipe().let { it[0] to it[1] }
        try {
            return withContext(Dispatchers.IO) {
                val id = output.use { shell.start(command, it) }
                val watch = launch(start = CoroutineStart.UNDISPATCHED) {
                    // Closing our end wakes the read below.
                    try { awaitCancellation() } finally { runCatching { shell.kill(id) } }
                }
                try {
                    ParcelFileDescriptor.AutoCloseInputStream(input).use(read).also { ended(shell.waitFor(id)) }
                } finally {
                    watch.cancel()
                }
            }
        } catch (e: RemoteException) {
            throw IOException(e)
        } catch (e: IOException) {
            currentCoroutineContext().ensureActive()
            throw e
        } finally {
            input.close()
        }
    }

    companion object {
        const val MANAGER = "moe.shizuku.privileged.api"
    }
}
