package com.g2806.androidutilities.link

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.flyfishxu.kadb.mdns.KadbMdnsAndroid
import com.flyfishxu.kadb.mdns.MdnsEndpoint
import com.flyfishxu.kadb.mdns.MdnsServiceType
import com.g2806.androidutilities.core.Address
import com.g2806.androidutilities.core.serialOfService
import java.net.NetworkInterface
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * A device with Wireless debugging on, as the network announces it. It can have several [addresses]: the port changes
 * each time it is turned on, and an announcement that was cut off stays around for over an hour. [Adb.reachable] tells
 * which one is alive.
 */
data class Found(val serial: String, val addresses: List<Address>) {
    val host get() = addresses.first().host
}

data class Around(val connect: List<Found> = emptyList(), val pair: List<Found> = emptyList())

/** Finds the devices of the Wi-Fi network that have Wireless debugging on. */
class Discovery(context: Context) {
    private val mdns = KadbMdnsAndroid(context)

    val around: Flow<Around> = mdns.state.map { s ->
        val own = ownAddresses()
        // A device may also announce adb without encryption (port 5555): the paired connection goes first.
        fun List<MdnsEndpoint>.others() = filter { it.host !in own }
            .sortedBy { it.serviceType == MdnsServiceType.ADB }
            .groupBy({ serialOfService(it.name) }) { Address(it.host, it.port) }
            .map { (serial, addresses) -> Found(serial, addresses.distinct()) }
        Around(s.connectDevices.others(), s.pairDevices.others())
    }

    fun start() = mdns.start()
    fun stop() = mdns.stop()

    /** This phone may have Wireless debugging on too, and hears its own announcement. */
    private fun ownAddresses(): Set<String> = runCatching {
        NetworkInterface.getNetworkInterfaces().asSequence().flatMap { it.inetAddresses.asSequence() }.mapNotNull { it.hostAddress }.toSet()
    }.getOrDefault(emptySet())
}

/** Android 17 asks the person before an app may talk to the local network. */
object LocalNetwork {
    const val PERMISSION = Manifest.permission.ACCESS_LOCAL_NETWORK

    fun blocked(context: Context) = Build.VERSION.SDK_INT >= 37 &&
        ContextCompat.checkSelfPermission(context, PERMISSION) != PackageManager.PERMISSION_GRANTED
}
