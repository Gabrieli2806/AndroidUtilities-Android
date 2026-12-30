package com.g2806.androidutilities.local

import android.os.ParcelFileDescriptor
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import kotlin.system.exitProcess

/** The side that Shizuku runs, as the shell user in a process of its own. Its name is kept in proguard-rules.pro. */
class ShellService : IShellService.Stub() {
    private val running = ConcurrentHashMap<Int, Process>()
    private val lastId = AtomicInteger()

    override fun start(command: String, output: ParcelFileDescriptor): Int {
        val process = ProcessBuilder("sh", "-c", command).redirectErrorStream(true).start()
        process.outputStream.close()
        val id = lastId.incrementAndGet()
        running[id] = process
        thread(name = "output-$id") {
            try {
                ParcelFileDescriptor.AutoCloseOutputStream(output).use { out -> process.inputStream.copyTo(out, 16 * 1024) }
            } catch (_: java.io.IOException) {
                // The app stopped reading.
                process.destroy()
            }
        }
        return id
    }

    override fun waitFor(id: Int): Int = (running[id] ?: return -1).waitFor().also { running.remove(id) }

    override fun kill(id: Int) { running.remove(id)?.destroy() }

    override fun destroy() {
        running.values.forEach(Process::destroy)
        exitProcess(0)
    }
}
