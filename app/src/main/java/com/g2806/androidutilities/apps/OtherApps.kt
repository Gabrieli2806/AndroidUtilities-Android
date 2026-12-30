package com.g2806.androidutilities.apps

import android.content.Context
import com.flyfishxu.kadb.Kadb
import com.g2806.androidutilities.core.Address
import com.g2806.androidutilities.core.RemoteApp
import com.g2806.androidutilities.core.RemoteApps
import com.g2806.androidutilities.core.ScrcpyServer
import com.g2806.androidutilities.link.Adb
import com.g2806.androidutilities.link.run
import java.io.IOException
import java.text.Collator
import kotlin.random.Random
import kotlinx.coroutines.withTimeout
import okio.source

/** Copies scrcpy's server to the device, one file per use: it deletes its own file when it ends. */
fun Kadb.pushServer(context: Context, scid: Int) {
    context.assets.open("scrcpy-server").source().use { push(it, ScrcpyServer.remoteJar(scid), 420 /* rw-r--r-- */, System.currentTimeMillis()) }
}

fun newScid() = Random.nextInt(1, Int.MAX_VALUE)

/** The apps of the other device. */
class OtherApps(private val context: Context) {
    /** With their names: adb alone only knows package names, so scrcpy's server is asked. */
    suspend fun list(address: Address): List<RemoteApp> = withTimeout(60_000) {
        val scid = newScid()
        val output = Adb.use(address) { adb ->
            adb.pushServer(context, scid)
            adb.shell(ScrcpyServer.listAppsCommand(scid)).allOutput
        }
        val order = Collator.getInstance()
        RemoteApps.parse(output).sortedWith { a, b -> order.compare(a.name, b.name) }
            .ifEmpty { throw IOException(output.trim().takeLast(300)) }
    }

    suspend fun uninstall(address: Address, packageName: String) {
        require(RemoteApps.isPackageName(packageName))
        val out = Adb.use(address) { it.shell("pm uninstall --user current $packageName").allOutput }
        if (!out.contains("Success")) throw IOException(out.trim())
    }

    suspend fun launch(address: Address, packageName: String) {
        require(RemoteApps.isPackageName(packageName))
        Adb.use(address) { adb ->
            val activity = adb.run("cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.LAUNCHER $packageName")
                .trim().lines().last().trim()
            if (!activity.startsWith("$packageName/") || activity.any { it == '\'' || it.isWhitespace() }) throw IOException(activity)
            adb.run("am start -n '$activity'")
        }
    }
}
