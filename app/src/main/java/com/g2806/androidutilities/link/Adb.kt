package com.g2806.androidutilities.link

import com.flyfishxu.kadb.DelayedAckMode
import com.flyfishxu.kadb.Kadb
import com.flyfishxu.kadb.KadbOptions
import com.g2806.androidutilities.core.Address
import com.g2806.androidutilities.data.SavedDevice
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

/** adb to another device, one connection per job: a mirror, a copy and a list never wait for each other. */
object Adb {
    private const val CONNECT_TIMEOUT_MS = 6_000
    private const val PROBE_TIMEOUT_MS = 1_500
    private const val COMMAND_TIMEOUT_MS = 20_000L

    fun open(address: Address): Kadb =
        Kadb.create(address.host, address.port, CONNECT_TIMEOUT_MS, 0, KadbOptions(delayedAckMode = DelayedAckMode.ENABLED))

    /** The first of [addresses], in their order, that takes a connection; the first of all when none does. */
    suspend fun reachable(addresses: List<Address>): Address {
        if (addresses.size == 1) return addresses.first()
        return withContext(Dispatchers.IO) {
            addresses.map { a ->
                async {
                    runCatching { Socket().use { it.connect(InetSocketAddress(a.host, a.port), PROBE_TIMEOUT_MS) } }.isSuccess
                }
            }.awaitAll().indexOf(true).let { addresses[it.coerceAtLeast(0)] }
        }
    }

    /** Runs blocking [block] with a connection of its own; cancelling closes the connection, which ends the block. */
    suspend fun <T> use(address: Address, block: (Kadb) -> T): T {
        val adb = open(address)
        try {
            return withContext(Dispatchers.IO) {
                val watch = launch(start = CoroutineStart.UNDISPATCHED) {
                    try { awaitCancellation() } finally { adb.close() }
                }
                try { block(adb) } finally { watch.cancel() }
            }
        } catch (e: Exception) {
            // A closed connection fails the block with its own error: the cancellation is what happened.
            currentCoroutineContext().ensureActive()
            throw e
        } finally {
            adb.close()
        }
    }

    /** One shell command; throws with what it printed when it failed. */
    suspend fun shell(address: Address, command: String): String = withTimeout(COMMAND_TIMEOUT_MS) {
        use(address) { it.run(command) }
    }

    /** Connects and asks the device who it is. */
    suspend fun identify(address: Address): SavedDevice {
        val lines = shell(
            address,
            "getprop ro.serialno; getprop ro.product.manufacturer; getprop ro.product.model; getprop ro.build.version.release; settings get global device_name",
        ).lines().map(String::trim)
        fun line(i: Int) = lines.getOrNull(i).orEmpty()
        val model = line(2).ifEmpty { "Android" }
        return SavedDevice(
            serial = line(0).ifEmpty { address.toString() },
            name = line(4).takeUnless { it.isEmpty() || it == "null" } ?: model,
            model = listOf(line(1).replaceFirstChar(Char::uppercase), model).filter(String::isNotEmpty).joinToString(" "),
            android = line(3),
            host = address.host,
            port = address.port,
        )
    }
}

fun Kadb.run(command: String): String {
    val r = shell(command)
    if (r.exitCode != 0) throw IOException(r.allOutput.trim().ifEmpty { "Exit code ${r.exitCode}" })
    return r.output
}
