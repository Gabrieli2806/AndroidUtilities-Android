package com.g2806.androidutilities.ui.screens

import android.content.Intent
import android.text.format.Formatter
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.g2806.androidutilities.AppViewModel
import com.g2806.androidutilities.Load
import com.g2806.androidutilities.R
import com.g2806.androidutilities.core.Cleanup
import com.g2806.androidutilities.core.DeviceFacts
import com.g2806.androidutilities.core.InstalledApp
import com.g2806.androidutilities.core.LogLevel
import com.g2806.androidutilities.core.LogLine
import com.g2806.androidutilities.tools.Tools
import com.g2806.androidutilities.ui.Page
import com.g2806.androidutilities.ui.problemText
import kotlinx.coroutines.delay

enum class ToolPage { FILES, CLEANUP, LOG }

/** The utilities of a phone: how it is, and the way to the others. [recordName] names a recording; null for this phone, which has neither that nor files. */
@Composable
fun ToolsHome(tools: Tools, recordName: String?, open: (ToolPage) -> Unit) {
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(tools, owner) { owner.repeatOnLifecycle(Lifecycle.State.STARTED) { tools.followFacts() } }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Facts(tools)
        if (recordName != null) Entry(Icons.Default.Folder, R.string.files, R.string.files_about) { open(ToolPage.FILES) }
        Entry(Icons.Default.CleaningServices, R.string.cleanup, R.string.cleanup_about) { open(ToolPage.CLEANUP) }
        Entry(Icons.AutoMirrored.Filled.Article, R.string.log, R.string.log_about) { open(ToolPage.LOG) }
        if (recordName != null) RecordRow(tools, recordName)
    }
}

@Composable
private fun Entry(icon: androidx.compose.ui.graphics.vector.ImageVector, title: Int, about: Int, onClick: () -> Unit) = ListItem(
    modifier = Modifier.clickable(onClick = onClick),
    leadingContent = { Icon(icon, null, tint = MaterialTheme.colorScheme.primary) },
    headlineContent = { Text(stringResource(title)) },
    supportingContent = { Text(stringResource(about)) },
)

@Composable
private fun Facts(tools: Tools) = Card(Modifier.fillMaxWidth().padding(16.dp)) {
    val context = LocalContext.current
    fun size(b: Long) = Formatter.formatShortFileSize(context, b)
    Column(Modifier.padding(16.dp), Arrangement.spacedBy(10.dp)) {
        when (val load = tools.facts) {
            Load.Loading -> CircularProgressIndicator(Modifier.size(24.dp))
            is Load.Failed -> Text(problemText(load.problem))
            is Load.Ready -> {
                val f: DeviceFacts = load.value
                Text(f.model, style = MaterialTheme.typography.titleMedium)
                f.batteryPercent?.let { p ->
                    val state = buildList {
                        add(stringResource(R.string.percent, p))
                        f.batteryCelsius?.let { add(stringResource(R.string.celsius, it)) }
                        if (f.charging == true) add(stringResource(R.string.charging))
                        // Android only tells good (2) from the failures.
                        f.batteryHealth?.let { if (it > 2) add(stringResource(R.string.battery_bad)) }
                    }.joinToString(" · ")
                    Meter(stringResource(R.string.battery), state, p / 100f)
                }
                Space(R.string.storage, f.storageFree, f.storageTotal, ::size)
                Space(R.string.memory, f.memoryFree, f.memoryTotal, ::size)
                Line(R.string.system, stringResource(R.string.system_value, f.android, f.sdk ?: 0, f.securityPatch))
                Line(R.string.chip, listOf(f.chip, f.abi).filter(String::isNotEmpty).joinToString(" · "))
                Line(R.string.screen, listOfNotNull(f.screen.ifEmpty { null }, f.density?.let { "$it dpi" }).joinToString(" · "))
                f.uptimeSeconds?.let { Line(R.string.uptime, stringResource(R.string.uptime_value, it / 86_400, it / 3_600 % 24, it / 60 % 60)) }
            }
        }
    }
}

@Composable
private fun Space(name: Int, free: Long?, total: Long?, size: (Long) -> String) {
    if (free != null && total != null && total > 0) Meter(stringResource(name), stringResource(R.string.free_of, size(free), size(total)), 1f - free.toFloat() / total)
}

@Composable
private fun Meter(name: String, value: String, part: Float) = Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        Text(name, style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    LinearProgressIndicator({ part.coerceIn(0f, 1f) }, Modifier.fillMaxWidth())
}

@Composable
private fun Line(name: Int, value: String) {
    if (value.isEmpty()) return
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(16.dp)) {
        Text(stringResource(name), style = MaterialTheme.typography.bodyMedium)
        Text(value, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.End)
    }
}

@Composable
private fun RecordRow(tools: Tools, name: String) {
    val state = tools.record
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(state) { while (state is Tools.Record.On) { now = System.currentTimeMillis(); delay(500) } }
    val busy = state is Tools.Record.Starting || state is Tools.Record.Saving
    ListItem(
        modifier = Modifier.clickable(enabled = !busy) { if (state is Tools.Record.On) tools.stopRecording() else tools.startRecording(name) },
        leadingContent = {
            when {
                busy -> CircularProgressIndicator(Modifier.size(24.dp))
                state is Tools.Record.On -> Icon(Icons.Default.Stop, null, tint = MaterialTheme.colorScheme.error)
                else -> Icon(Icons.Default.FiberManualRecord, null, tint = MaterialTheme.colorScheme.error)
            }
        },
        headlineContent = { Text(stringResource(if (state is Tools.Record.On) R.string.record_stop else R.string.record)) },
        supportingContent = {
            Text(
                when (state) {
                    Tools.Record.Off -> stringResource(R.string.record_about)
                    Tools.Record.Starting -> stringResource(R.string.record_starting)
                    is Tools.Record.On -> ((now - state.since).coerceAtLeast(0) / 1000).let { stringResource(R.string.record_on, it / 60, it % 60) }
                    Tools.Record.Saving -> stringResource(R.string.record_saving)
                    is Tools.Record.Saved -> stringResource(R.string.record_saved, state.name)
                },
            )
        },
    )
}

@Composable
fun ToolTitle(title: Int, back: () -> Unit, actions: @Composable () -> Unit = {}) =
    Row(Modifier.padding(start = 4.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
        Text(stringResource(title), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
        actions()
    }

// ---- Cleanup

private enum class Shown(val text: Int) { USER(R.string.installed_apps), SYSTEM(R.string.system_apps), DISABLED(R.string.disabled_apps) }

@Composable
fun CleanupScreen(model: AppViewModel, tools: Tools, name: (String) -> String?, modifier: Modifier, back: () -> Unit) {
    val context = LocalContext.current
    var shown by rememberSaveable { mutableStateOf(Shown.USER) }
    var search by rememberSaveable { mutableStateOf("") }
    var disable by remember { mutableStateOf<InstalledApp?>(null) }
    var remove by remember { mutableStateOf<InstalledApp?>(null) }
    var trim by remember { mutableStateOf(false) }
    LaunchedEffect(tools) { tools.loadCleanup(quiet = tools.cleanup is Load.Ready) }

    Page(modifier) {
        ToolTitle(R.string.cleanup, back)
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            FilledTonalButton({ trim = true }, enabled = !tools.trimming) {
                if (tools.trimming) CircularProgressIndicator(Modifier.size(18.dp)) else Icon(Icons.Default.DeleteSweep, null, Modifier.size(18.dp))
                Text(stringResource(if (tools.trimming) R.string.trimming else R.string.trim), Modifier.padding(start = 8.dp))
            }
            tools.freed?.let { Text(stringResource(R.string.freed, Formatter.formatShortFileSize(context, it)), style = MaterialTheme.typography.bodyMedium) }
        }
        SearchBox(search) { search = it }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), Arrangement.spacedBy(8.dp)) {
            Shown.entries.forEach { s -> FilterChip(shown == s, { shown = s }, { Text(stringResource(s.text)) }) }
        }
        when (val load = tools.cleanup) {
            Load.Loading -> Busy(stringResource(R.string.loading_apps))
            is Load.Failed -> Empty(problemText(load.problem))
            is Load.Ready -> {
                val report = load.value
                val rows = remember(report, shown, search) {
                    report.apps.filter { a ->
                        when (shown) { Shown.USER -> !a.system && a.enabled; Shown.SYSTEM -> a.system && a.enabled; Shown.DISABLED -> !a.enabled }
                    }.map { it to (name(it.packageName) ?: it.packageName) }
                        .filter { (a, n) -> n.contains(search, true) || a.packageName.contains(search, true) }
                        .sortedWith(compareByDescending<Pair<InstalledApp, String>> { it.first.size?.total ?: 0 }.thenBy { it.second.lowercase() })
                }
                if (rows.isEmpty()) Empty(stringResource(R.string.no_apps))
                else if (rows.none { it.first.size != null }) Text(stringResource(R.string.no_sizes), Modifier.padding(16.dp, 8.dp), style = MaterialTheme.typography.bodySmall)
                LazyColumn(Modifier.weight(1f)) {
                    items(rows, key = { it.first.packageName }) { (app, title) ->
                        val vital = Cleanup.isVital(app.packageName, report)
                        var menu by remember { mutableStateOf(false) }
                        val size = app.size
                        val about = if (size == null) app.packageName else stringResource(R.string.app_size, Formatter.formatShortFileSize(context, size.total), Formatter.formatShortFileSize(context, size.cache))
                        AppRow(model, title, app.packageName, about, { if (!vital) menu = true }, Modifier.alpha(if (app.enabled) 1f else 0.6f)) {
                            when {
                                app.packageName in tools.working -> CircularProgressIndicator(Modifier.size(24.dp))
                                vital -> Text(stringResource(R.string.needed), style = MaterialTheme.typography.bodySmall)
                                else -> Box {
                                    IconButton({ menu = true }) { Icon(Icons.Default.MoreVert, stringResource(R.string.options, title)) }
                                    DropdownMenu(menu, { menu = false }) {
                                        if (app.enabled) DropdownMenuItem({ Text(stringResource(R.string.disable)) }, { menu = false; disable = app })
                                        else DropdownMenuItem({ Text(stringResource(R.string.enable)) }, { menu = false; tools.setEnabled(app, true) })
                                        if (!app.system) DropdownMenuItem({ Text(stringResource(R.string.uninstall)) }, { menu = false; remove = app })
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    fun title(a: InstalledApp) = name(a.packageName) ?: a.packageName
    if (trim) Ask(stringResource(R.string.trim), stringResource(R.string.trim_text), stringResource(R.string.trim), { trim = false }) { tools.trimCaches() }
    disable?.let { a ->
        Ask(stringResource(R.string.disable_title, title(a)), stringResource(if (a.system) R.string.disable_text_system else R.string.disable_text), stringResource(R.string.disable), { disable = null }) { tools.setEnabled(a, false) }
    }
    remove?.let { a ->
        Ask(stringResource(R.string.uninstall_title_here, title(a)), stringResource(R.string.uninstall_text), stringResource(R.string.uninstall), { remove = null }) { tools.uninstall(a) }
    }
}

// ---- The log

@Composable
fun LogScreen(tools: Tools, apps: List<Pair<String, String>>, modifier: Modifier, back: () -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(tools, owner) { owner.repeatOnLifecycle(Lifecycle.State.STARTED) { tools.followLog() } }
    val filter = tools.logFilter
    val lines by remember { derivedStateOf { tools.log.filter(tools.logFilter::matches) } }
    val list = rememberLazyListState()
    // Follows the newest line while the person is at the end, and stays put when they scroll up to read.
    val atEnd by remember { derivedStateOf { !list.canScrollForward } }
    var follow by remember { mutableStateOf(true) }
    LaunchedEffect(list.isScrollInProgress) { if (!list.isScrollInProgress) follow = atEnd }
    LaunchedEffect(lines.lastOrNull()?.id, lines.size) { if (follow && lines.isNotEmpty()) list.scrollToItem(lines.lastIndex) }
    var pick by remember { mutableStateOf(false) }

    Page(modifier) {
        ToolTitle(R.string.log, back) {
            IconButton({ tools.logPaused = !tools.logPaused }) {
                Icon(if (tools.logPaused) Icons.Default.PlayArrow else Icons.Default.Pause, stringResource(if (tools.logPaused) R.string.log_resume else R.string.log_pause))
            }
            IconButton({
                // An intent holds little: the last lines are the ones that matter.
                val text = lines.takeLast(1_500).joinToString("\n", transform = LogLine::toString).takeLast(200_000)
                context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null))
            }, enabled = lines.isNotEmpty()) { Icon(Icons.Default.Share, stringResource(R.string.log_share)) }
            IconButton({ tools.clearLog() }) { Icon(Icons.Default.DeleteSweep, stringResource(R.string.log_clear)) }
        }
        SearchBox(filter.text, R.string.log_search) { tools.logFilter = filter.copy(text = it) }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), Arrangement.spacedBy(8.dp)) {
            FilterChip(tools.logApp != null, { if (tools.logApp != null) tools.limitLog(null) else pick = true }, {
                Text(tools.logApp?.let { p -> apps.firstOrNull { it.first == p }?.second ?: p } ?: stringResource(R.string.log_app))
            }, trailingIcon = if (tools.logApp != null) ({ Icon(Icons.Default.Close, stringResource(R.string.clear), Modifier.size(18.dp)) }) else null)
            FilterChip(filter.crashes, { tools.logFilter = filter.copy(crashes = !filter.crashes) }, { Text(stringResource(R.string.log_crashes)) })
            listOf(LogLevel.VERBOSE to R.string.log_all, LogLevel.INFO to R.string.log_info, LogLevel.WARN to R.string.log_warnings, LogLevel.ERROR to R.string.log_errors).forEach { (level, text) ->
                FilterChip(filter.level == level, { tools.logFilter = filter.copy(level = level) }, { Text(stringResource(text)) })
            }
        }
        tools.logProblem?.let { Text(stringResource(R.string.log_cut), Modifier.padding(16.dp, 4.dp), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        if (lines.isEmpty()) Empty(stringResource(R.string.log_empty))
        LazyColumn(Modifier.weight(1f).padding(top = 4.dp), list) {
            items(lines, key = { it.id }) { l ->
                Text(
                    "${l.time} ${l.level.letter} ${l.tag}: ${l.message}", Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 1.dp),
                    fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 14.sp,
                    color = when (l.level) {
                        LogLevel.ERROR, LogLevel.FATAL -> MaterialTheme.colorScheme.error
                        LogLevel.WARN -> MaterialTheme.colorScheme.tertiary
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                )
            }
        }
    }

    if (pick) {
        var search by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pick = false },
            title = { Text(stringResource(R.string.log_app)) },
            text = {
                Column {
                    SearchBox(search) { search = it }
                    LazyColumn(Modifier.weight(1f, fill = false)) {
                        items(apps.filter { it.second.contains(search, true) || it.first.contains(search, true) }, key = { it.first }) { (packageName, title) ->
                            Column(Modifier.fillMaxWidth().clickable { pick = false; tools.limitLog(packageName) }.padding(8.dp)) {
                                Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(packageName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton({ pick = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
fun SearchBox(text: String, hint: Int = R.string.search_apps, change: (String) -> Unit) = OutlinedTextField(
    text, change, Modifier.fillMaxWidth().padding(16.dp, 8.dp), singleLine = true,
    placeholder = { Text(stringResource(hint)) }, leadingIcon = { Icon(Icons.Default.Search, null) },
    trailingIcon = { if (text.isNotEmpty()) IconButton({ change("") }) { Icon(Icons.Default.Close, stringResource(R.string.clear)) } },
)
