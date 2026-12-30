package com.g2806.androidutilities.mirror

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.util.Log
import android.view.Surface
import com.flyfishxu.kadb.Kadb
import com.flyfishxu.kadb.shell.AdbShellPacket
import com.flyfishxu.kadb.stream.AdbStream
import com.g2806.androidutilities.apps.newScid
import com.g2806.androidutilities.apps.pushServer
import com.g2806.androidutilities.core.Address
import com.g2806.androidutilities.core.ControlMessages
import com.g2806.androidutilities.core.DeviceMessages
import com.g2806.androidutilities.core.MirrorOptions
import com.g2806.androidutilities.core.ScrcpyServer
import com.g2806.androidutilities.core.VideoEvent
import com.g2806.androidutilities.core.VideoStream
import com.g2806.androidutilities.link.Adb
import com.g2806.androidutilities.link.Failure
import com.g2806.androidutilities.link.Problem
import com.g2806.androidutilities.link.problemOf
import java.io.DataInputStream
import java.io.EOFException
import java.io.IOException
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface MirrorState {
    data object Connecting : MirrorState
    data class Live(val width: Int, val height: Int) : MirrorState

    /** [problem] is null when the connection was simply cut. */
    data class Ended(val problem: Problem?) : MirrorState
}

/**
 * One scrcpy session: the server starts on the other device through adb, its video goes to [decoder] and what the
 * person does goes back on the control socket. Everything runs over one adb connection of its own.
 */
class MirrorSession(private val context: Context, private val address: Address, private val options: MirrorOptions, private val screenOff: Boolean) {
    private val adb: Kadb = Adb.open(address)
    private val decoder = Decoder()
    private val outgoing = LinkedBlockingQueue<ByteArray>()
    private val closed = AtomicBoolean()
    private val serverLog = ArrayDeque<String>()
    @Volatile private var serverEnded = false
    private val _state = MutableStateFlow<MirrorState>(MirrorState.Connecting)

    val state: StateFlow<MirrorState> = _state.asStateFlow()

    fun start() {
        thread(name = "mirror-video") { video() }
    }

    fun setSurface(surface: Surface?) {
        // Waits for the decoder at most as long as one frame takes.
        decoder.setSurface(surface)
        if (surface != null && _state.value is MirrorState.Live) send(ControlMessages.resetVideo())
    }

    fun send(message: ByteArray) { if (!closed.get()) outgoing += message }

    fun close() {
        if (!closed.compareAndSet(false, true)) return
        outgoing += END
        // Closing writes to the network, which the main thread may not do. The server ends when its sockets close.
        thread(name = "mirror-close") {
            adb.close()
            decoder.setSurface(null)
        }
    }

    private fun video() {
        try {
            val scid = newScid()
            adb.pushServer(context, scid)
            val server = adb.openShell(ScrcpyServer.mirrorCommand(scid, options))
            thread(name = "mirror-server") {
                try {
                    while (true) {
                        val text = when (val p = server.read()) {
                            is AdbShellPacket.StdOut -> p.payload
                            is AdbShellPacket.StdError -> p.payload
                            is AdbShellPacket.Exit -> break
                        }.decodeToString()
                        text.lines().map(String::trim).filter(String::isNotEmpty).forEach(::serverLine)
                    }
                } catch (_: Exception) {
                } finally {
                    serverEnded = true
                }
            }
            val videoSocket = connect(ScrcpyServer.socket(scid))
            // One byte says that the server itself took the connection.
            videoSocket.source.readByte()
            val control = adb.open(ScrcpyServer.socket(scid))
            thread(name = "mirror-control") { control(control) }
            thread(name = "mirror-answers") {
                runCatching {
                    val input = DataInputStream(control.source.inputStream())
                    while (true) {
                        val text = DeviceMessages.nextClipboard(input)
                        if (closed.get()) break
                        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(null, text))
                    }
                }.onFailure { if (!closed.get()) Log.w(TAG, "Answers ended", it) }
            }

            val stream = VideoStream(videoSocket.source.inputStream())
            Log.i(TAG, "Mirroring ${stream.readDeviceName()}")
            stream.readCodec()
            if (screenOff) send(ControlMessages.displayPower(false))
            var size = VideoEvent.Size(0, 0)
            while (true) {
                when (val e = stream.read()) {
                    is VideoEvent.Size -> { size = e; _state.value = MirrorState.Live(e.width, e.height) }
                    is VideoEvent.Config -> decoder.configure(e, size)
                    is VideoEvent.Frame -> decoder.decode(e)
                }
            }
        } catch (e: Exception) {
            if (!closed.get()) {
                Log.w(TAG, "Mirror ended", e)
                _state.value = MirrorState.Ended(failure()?.let { Problem(Failure.OTHER, it) } ?: if (e is EOFException) null else problemOf(e))
            }
            close()
        }
    }

    /** The server needs a moment before it listens; until then the device refuses the socket. */
    private fun connect(socket: String): AdbStream {
        val limit = System.nanoTime() + 15_000_000_000
        while (true) {
            try {
                return adb.open(socket)
            } catch (e: IOException) {
                if (closed.get() || serverEnded || !adb.connectionCheck() || System.nanoTime() > limit) throw e
            }
            Thread.sleep(80)
        }
    }

    private fun control(stream: AdbStream) {
        try {
            while (true) {
                var m = outgoing.take()
                // All that is waiting goes in one write: each write costs a trip to the device and back.
                while (true) {
                    if (m === END) return
                    stream.sink.write(m)
                    m = outgoing.poll() ?: break
                }
                stream.sink.flush()
            }
        } catch (e: Exception) {
            if (!closed.get()) Log.w(TAG, "Control ended", e)
        }
    }

    private fun serverLine(line: String) = synchronized(serverLog) {
        Log.i(TAG, line)
        serverLog += line
        if (serverLog.size > 40) serverLog.removeFirst()
    }

    private fun failure(): String? = synchronized(serverLog) { serverLog.lastOrNull { "ERROR" in it || "Exception" in it } }

    private companion object {
        const val TAG = "Mirror"
        val END = ByteArray(0)
    }
}
