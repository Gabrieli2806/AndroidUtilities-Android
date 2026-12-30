package com.g2806.androidutilities.link

import com.g2806.androidutilities.core.Address
import com.g2806.androidutilities.core.briefAnswer
import java.io.IOException
import java.io.InputStream

/** A command that ran and said no; the message is what it printed. */
class CommandFailed(output: String) : IOException(briefAnswer(output))

/** Where commands run: the other phone over adb, or this one through Shizuku. The utilities do not know which. */
interface Shell {
    /** Runs [command] and returns what it printed; throws [CommandFailed] when it failed. */
    suspend fun run(command: String): String

    /** Runs [command] while [read] takes its output as it comes. Cancelling ends the command. */
    suspend fun <T> stream(command: String, read: (InputStream) -> T): T
}

/** The other phone. [address] is asked each time, since its port changes. */
class RemoteShell(private val address: suspend () -> Address) : Shell {
    override suspend fun run(command: String) = Adb.use(address()) { adb ->
        val r = adb.shell(command)
        if (r.exitCode != 0) throw CommandFailed(r.allOutput.trim().ifEmpty { "Exit code ${r.exitCode}" })
        r.allOutput
    }

    override suspend fun <T> stream(command: String, read: (InputStream) -> T): T =
        Adb.use(address()) { adb -> adb.open("exec:( $command ) 2>&1").use { read(it.source.inputStream()) } }
}
