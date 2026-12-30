package com.g2806.androidutilities

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.flyfishxu.kadb.Kadb
import com.g2806.androidutilities.apps.LocalApp
import com.g2806.androidutilities.apps.LocalApps
import com.g2806.androidutilities.apps.OtherApps
import com.g2806.androidutilities.core.Address
import com.g2806.androidutilities.core.RemoteApp
import com.g2806.androidutilities.core.RemoteFile
import com.g2806.androidutilities.data.AppSettings
import com.g2806.androidutilities.data.SavedDevice
import com.g2806.androidutilities.link.Adb
import com.g2806.androidutilities.link.Around
import com.g2806.androidutilities.link.Discovery
import com.g2806.androidutilities.link.Failure
import com.g2806.androidutilities.link.Found
import com.g2806.androidutilities.link.Problem
import com.g2806.androidutilities.link.RemoteShell
import com.g2806.androidutilities.link.isUnreachable
import com.g2806.androidutilities.link.problemOf
import com.g2806.androidutilities.mirror.MirrorSession
import com.g2806.androidutilities.tools.RemoteFiles
import com.g2806.androidutilities.tools.Tools
import com.g2806.androidutilities.ui.screens.ToolPage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull

enum class Tab { DEVICES, THIS_PHONE, SETTINGS }

/** A row of the Devices page. */
data class DeviceRow(val serial: String, val saved: SavedDevice?, val found: Found?) {
    val online get() = found != null
}

sealed interface Load<out T> {
    data object Loading : Load<Nothing>
    data class Ready<T>(val value: T) : Load<T>
    data class Failed(val problem: Problem) : Load<Nothing>
}

class AppViewModel(private val app: Application) : AndroidViewModel(app) {
    private val owner = app as App
    private val discovery = Discovery(app)
    private val otherApps = OtherApps(app)
    val localApps = LocalApps(app)
    val transfers = owner.transfers
    val settingsRepository = owner.settings

    val settings = settingsRepository.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val around = discovery.around.stateIn(viewModelScope, SharingStarted.Eagerly, Around())

    /** The devices known and the ones on the network, the reachable ones first. */
    val devices = combine(settingsRepository.devices, around) { saved, a ->
        val known = saved.map { d -> DeviceRow(d.serial, d, a.connect.firstOrNull { it.serial == d.serial }) }
        val new = a.connect.filter { f -> saved.none { it.serial == f.serial } }.map { DeviceRow(it.serial, null, it) }
        (known + new).sortedByDescending { it.online }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // ---- Where the person is

    var tab by mutableStateOf(Tab.DEVICES)

    /** The utility open on top of a page. */
    var toolPage by mutableStateOf<ToolPage?>(null)

    /** The tab of the device's page, kept while a utility is open on top. */
    var deviceTab by mutableStateOf(0)
    var device by mutableStateOf<SavedDevice?>(null)
        private set
    var mirroring by mutableStateOf(false)
        private set
    var pairing by mutableStateOf(false)

    /** The serial or address being connected to. */
    var connecting by mutableStateOf<String?>(null)
        private set
    var problem by mutableStateOf<Problem?>(null)

    var local by mutableStateOf<Load<List<LocalApp>>>(Load.Loading)
        private set
    var remote by mutableStateOf<Load<List<RemoteApp>>>(Load.Loading)
        private set

    private var connectJob: Job? = null
    private var remoteJob: Job? = null

    init {
        viewModelScope.launch { transfers.filesSent.drop(1).collect { files?.load(quiet = true) } }
        viewModelScope.launch { transfers.arrivals.drop(1).collect { if (device != null) { loadLocal(); loadRemote(quiet = true) } } }
    }

    fun startDiscovery() = discovery.start()
    fun stopDiscovery() = discovery.stop()

    fun open(row: DeviceRow) {
        connect(row.found?.addresses ?: row.saved?.let { listOf(Address(it.host, it.port)) } ?: return, row.serial)
    }

    fun connect(addresses: List<Address>, key: String = addresses.first().toString()) {
        connectJob?.cancel()
        connecting = key
        problem = null
        connectJob = viewModelScope.launch {
            try {
                enter(Adb.identify(Adb.reachable(addresses)))
            } catch (e: Exception) {
                if (e is CancellationException && e !is TimeoutCancellationException) throw e
                problem = problemOf(e)
            } finally {
                if (connecting == key) connecting = null
            }
        }
    }

    private suspend fun enter(found: SavedDevice) {
        settingsRepository.remember(found)
        val d = settingsRepository.devices.first().firstOrNull { it.serial == found.serial } ?: found
        device = d
        deviceTab = 0
        toolsJob?.cancel()
        val job = SupervisorJob(viewModelScope.coroutineContext[Job]).also { toolsJob = it }
        val shell = RemoteShell { addressOf(d) }
        val scope = CoroutineScope(viewModelScope.coroutineContext + job)
        tools = Tools(getApplication(), shell, scope) { problem = it }
        files = RemoteFiles(shell, scope)
        loadRemote()
    }

    fun leaveDevice() {
        remoteJob?.cancel()
        toolsJob?.cancel()
        toolPage = null
        tools = null
        files = null
        device = null
    }

    fun rename(d: SavedDevice, custom: String) {
        viewModelScope.launch { settingsRepository.rename(d.serial, custom) }
        if (device?.serial == d.serial) device = device?.copy(custom = custom.trim())
    }

    // ---- The utilities

    /** Those of the device that is open. */
    var tools by mutableStateOf<Tools?>(null)
        private set
    private var toolsJob: Job? = null

    /** The files of the device that is open. */
    var files by mutableStateOf<RemoteFiles?>(null)
        private set

    val localShell get() = owner.localShell
    val localTools by lazy { Tools(app, localShell, viewModelScope) { problem = it } }

    /** The name of an app of the device that is open: as it says, or as this phone knows it. */
    fun remoteName(packageName: String): String? =
        (remote as? Load.Ready)?.value?.firstOrNull { it.packageName == packageName }?.name ?: localApps.label(packageName)

    fun forget(serial: String) { viewModelScope.launch { settingsRepository.forget(serial) } }

    /**
     * Pairs with the code the other device shows, then connects: its connection address is another one, which the
     * network announces. Returns null when it went well.
     */
    suspend fun pair(addresses: List<Address>, code: String): Problem? {
        val address = Adb.reachable(addresses)
        try {
            withTimeout(20_000) { Kadb.pair(address.host, address.port, code, "${android.os.Build.MODEL} (Android Utilities)") }
        } catch (e: Exception) {
            if (e is CancellationException && e !is TimeoutCancellationException) throw e
            Log.w("Pair", "Pairing failed", e)
            return if (isUnreachable(e)) problemOf(e) else Problem(Failure.WRONG_CODE, e.message.orEmpty())
        }
        val found = withTimeoutOrNull(12_000) { around.first { a -> a.connect.any { it.host == address.host } } }
            ?.connect?.first { it.host == address.host }
        pairing = false
        if (found != null) connect(found.addresses, found.serial)
        return null
    }

    // ---- The device's page

    fun loadLocal() { viewModelScope.launch { local = Load.Ready(localApps.list()) } }

    fun loadRemote(quiet: Boolean = false) {
        val d = device ?: return
        remoteJob?.cancel()
        if (!quiet) remote = Load.Loading
        remoteJob = viewModelScope.launch {
            try {
                remote = Load.Ready(otherApps.list(addressOf(d)))
            } catch (e: Exception) {
                if (e is CancellationException && e !is TimeoutCancellationException) throw e
                Log.w("Apps", "Listing failed", e)
                if (!quiet) remote = Load.Failed(problemOf(e))
            }
        }
    }

    /** The port changes each time Wireless debugging is turned on: the one it answered on last, or what the network says now. */
    private suspend fun addressOf(d: SavedDevice): Address {
        val known = (device?.takeIf { it.serial == d.serial } ?: d).let { Address(it.host, it.port) }
        val address = Adb.reachable((listOf(known) + around.value.connect.firstOrNull { it.serial == d.serial }?.addresses.orEmpty()).distinct())
        if (address != known) d.copy(host = address.host, port = address.port).let { now ->
            settingsRepository.remember(now)
            if (device?.serial == d.serial) device = now
        }
        return address
    }

    fun send(app: LocalApp) = device?.let { d -> transfers.send(app, d.title) { addressOf(d) } }
    fun sendFile(uri: Uri, name: String) = device?.let { d -> transfers.sendFile(uri, name, d.title) { addressOf(d) } }
    fun fetch(app: RemoteApp) = device?.let { d -> transfers.fetch(app.name, app.packageName, d.title) { addressOf(d) } }

    fun saveFrom(app: RemoteApp) = device?.let { d -> transfers.saveFrom(app.name, app.packageName, d.title) { addressOf(d) } }

    fun sendFiles(uris: List<Uri>, folder: String) = device?.let { d -> uris.forEach { transfers.sendTo(it, folder, d.title) { addressOf(d) } } }
    fun bringFiles(folder: String, files: List<RemoteFile>) = device?.let { d -> files.forEach { transfers.bringFile(folder + it.name, d.title) { addressOf(d) } } }

    fun launchAndMirror(app: RemoteApp) = act { d ->
        otherApps.launch(addressOf(d), app.packageName)
        startMirror()
    }

    fun uninstall(app: RemoteApp) = act { d ->
        otherApps.uninstall(addressOf(d), app.packageName)
        delay(300)
        loadRemote(quiet = true)
    }

    private fun act(block: suspend (SavedDevice) -> Unit) {
        val d = device ?: return
        viewModelScope.launch {
            try {
                block(d)
            } catch (e: Exception) {
                if (e is CancellationException && e !is TimeoutCancellationException) throw e
                problem = problemOf(e)
            }
        }
    }

    // ---- The mirror

    var session by mutableStateOf<MirrorSession?>(null)
        private set
    private var mirrorJob: Job? = null

    fun startMirror() {
        mirroring = true
    }

    /** A new session: the first, after an error, or on coming back to the app. */
    fun resumeMirror() {
        val d = device ?: return
        if (!mirroring) return
        val s = settings.value ?: AppSettings()
        pauseMirror()
        mirrorJob = viewModelScope.launch {
            session = MirrorSession(getApplication(), addressOf(d), s.mirror, s.screenOff).also { it.start() }
        }
    }

    /** The app is no longer on screen: nothing is decoded, or sent over the network, for nobody. */
    fun pauseMirror() {
        mirrorJob?.cancel()
        session?.close()
        session = null
    }

    fun stopMirror() {
        mirroring = false
        pauseMirror()
    }

    override fun onCleared() {
        pauseMirror()
        discovery.stop()
    }
}
