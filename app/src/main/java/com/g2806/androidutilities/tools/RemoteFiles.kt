package com.g2806.androidutilities.tools

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.g2806.androidutilities.Load
import com.g2806.androidutilities.core.DeviceFiles
import com.g2806.androidutilities.core.RemoteFile
import com.g2806.androidutilities.link.Shell
import com.g2806.androidutilities.link.problemOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

/** The folder of the other phone that is on screen. */
class RemoteFiles(private val shell: Shell, private val scope: CoroutineScope) {
    var folder by mutableStateOf(DeviceFiles.HOME)
        private set

    /** What is in it; null inside when the phone does not let it be opened. */
    var content by mutableStateOf<Load<List<RemoteFile>?>>(Load.Loading)
        private set

    /** The names marked to be brought. */
    var marked by mutableStateOf<Set<String>>(emptySet())

    /** Where browsing can start: the shared storage and the memory cards. */
    var roots by mutableStateOf(listOf(DeviceFiles.HOME))
        private set

    val atRoot get() = folder in roots
    private var job: Job? = null

    fun start() {
        load(quiet = content is Load.Ready)
        scope.launch { runCatching { roots = listOf(DeviceFiles.HOME) + DeviceFiles.parseCards(shell.run(DeviceFiles.CARDS_COMMAND)) } }
    }

    fun open(path: String) {
        folder = DeviceFiles.asFolder(path)
        marked = emptySet()
        load()
    }

    fun up() = open(DeviceFiles.parent(folder))

    fun load(quiet: Boolean = false) {
        job?.cancel()
        if (!quiet) content = Load.Loading
        job = scope.launch {
            try {
                val list = withTimeout(30_000) { DeviceFiles.parse(shell.run(DeviceFiles.listCommand(folder))) }
                content = Load.Ready(list)
                marked = marked.intersect(list.orEmpty().map { it.name }.toSet())
            } catch (e: Exception) {
                if (e is CancellationException && e !is TimeoutCancellationException) throw e
                Log.w("Files", "Listing failed", e)
                content = Load.Failed(problemOf(e))
            }
        }
    }
}
