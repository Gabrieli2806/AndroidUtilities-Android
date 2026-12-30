package com.g2806.androidutilities.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.provider.Settings
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.g2806.androidutilities.AppViewModel
import com.g2806.androidutilities.Load
import com.g2806.androidutilities.R
import com.g2806.androidutilities.apps.LocalApp
import com.g2806.androidutilities.core.RemoteApp
import com.g2806.androidutilities.data.SavedDevice
import com.g2806.androidutilities.ui.Page
import com.g2806.androidutilities.ui.problemText
import com.g2806.androidutilities.ui.rememberAskNotifications

/** One device: see and control it, and the apps of both sides. */
@Composable
fun DeviceScreen(model: AppViewModel, device: SavedDevice, modifier: Modifier) {
    val context = LocalContext.current
    val tab = model.deviceTab
    var search by rememberSaveable { mutableStateOf("") }
    var renaming by remember { mutableStateOf(false) }
    var file by remember { mutableStateOf<Pair<Uri, String>?>(null) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) file = uri to (context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null } ?: "APK")
    }
    val askNotifications = rememberAskNotifications()

    // What was installed or removed while this page was not in front.
    LifecycleResumeEffect(Unit) {
        model.loadLocal()
        onPauseOrDispose { }
    }

    Page(modifier) {
        Row(Modifier.padding(start = 4.dp, end = 16.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton({ model.leaveDevice() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
            Column(Modifier.weight(1f)) {
                Text(device.title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(stringResource(R.string.device_about, device.model, device.android), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton({ renaming = true }) { Icon(Icons.Default.Edit, stringResource(R.string.rename)) }
        }
        Row(Modifier.fillMaxWidth().padding(16.dp, 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({ model.startMirror() }, Modifier.weight(1f)) {
                Icon(Icons.Default.ScreenShare, null, Modifier.size(18.dp))
                Text(stringResource(R.string.see_and_control), Modifier.padding(start = 8.dp), maxLines = 1)
            }
            FilledTonalButton({ pick.launch(arrayOf("*/*")) }) {
                Icon(Icons.Default.InstallMobile, null, Modifier.size(18.dp))
                Text(stringResource(R.string.install_apk), Modifier.padding(start = 8.dp), maxLines = 1)
            }
        }
        PrimaryTabRow(tab) {
            Tab(tab == 0, { model.deviceTab = 0 }, text = { Text(stringResource(R.string.on_this_phone)) })
            Tab(tab == 1, { model.deviceTab = 1 }, text = { Text(stringResource(R.string.on_the_other)) })
            Tab(tab == 2, { model.deviceTab = 2 }, text = { Text(stringResource(R.string.utilities)) })
        }
        if (tab < 2) SearchBox(search) { search = it }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (tab) {
                0 -> LocalList(model, search, device.title, askNotifications)
                1 -> RemoteList(model, search, device.title, askNotifications)
                else -> model.tools?.let { t -> ToolsHome(t, device.title) { model.toolPage = it } }
            }
        }
    }

    if (renaming) RenameDialog(device, { renaming = false }) { model.rename(device, it) }
    file?.let { (uri, name) ->
        Ask(stringResource(R.string.install_title, name, device.title), stringResource(R.string.install_text), stringResource(R.string.install), { file = null }) {
            askNotifications()
            model.sendFile(uri, name)
        }
    }
}

@Composable
private fun LocalList(model: AppViewModel, search: String, other: String, beforeCopy: () -> Unit) {
    val context = LocalContext.current
    var chosen by remember { mutableStateOf<LocalApp?>(null) }
    // Null while single apps are sent; else the packages marked.
    var marked by rememberSaveable { mutableStateOf<List<String>?>(null) }
    var sendMarked by remember { mutableStateOf(false) }
    val there = (model.remote as? Load.Ready)?.value?.map { it.packageName }?.toSet().orEmpty()
    when (val local = model.local) {
        is Load.Ready -> {
            val shown = local.value.filter { it.name.contains(search, true) || it.packageName.contains(search, true) }
            if (shown.isEmpty()) Empty(stringResource(R.string.no_apps))
            val marks = marked
            Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                if (marks == null) TextButton({ marked = emptyList() }) { Text(stringResource(R.string.send_several)) }
                else {
                    val all = shown.map { it.packageName }
                    Button({ sendMarked = true }, enabled = marks.isNotEmpty()) { Text(stringResource(R.string.send_count, marks.size)) }
                    TextButton({ marked = if (marks.containsAll(all)) emptyList() else (marks + all).distinct() }) { Text(stringResource(R.string.mark_all)) }
                    TextButton({ marked = null }) { Text(stringResource(R.string.cancel)) }
                }
            }
            LazyColumn(Modifier.weight(1f)) {
                items(shown, key = { it.packageName }) { app ->
                    val size = Formatter.formatShortFileSize(context, app.size)
                    AppRow(model, app.name, app.packageName, if (app.packageName in there) stringResource(R.string.already_there, size) else size, {
                        if (marks == null) chosen = app else marked = if (app.packageName in marks) marks - app.packageName else marks + app.packageName
                    }) {
                        if (marks == null) Icon(Icons.Default.Send, stringResource(R.string.send), tint = MaterialTheme.colorScheme.primary)
                        else Checkbox(app.packageName in marks, null)
                    }
                }
            }
            }
        }
        else -> Busy(stringResource(R.string.loading_apps))
    }
    val several = (model.local as? Load.Ready)?.value.orEmpty().filter { it.packageName in marked.orEmpty() }
    if (sendMarked) Ask(
        stringResource(R.string.send_several_title, several.size, other), stringResource(R.string.send_text, Formatter.formatShortFileSize(context, several.sumOf { it.size })),
        stringResource(R.string.send), { sendMarked = false },
    ) {
        beforeCopy()
        several.forEach { model.send(it) }
        marked = null
    }
    chosen?.let { app ->
        Ask(
            stringResource(R.string.send_title, app.name, other),
            stringResource(if (app.packageName in there) R.string.send_text_update else R.string.send_text, Formatter.formatShortFileSize(context, app.size)),
            stringResource(R.string.send), { chosen = null },
        ) { beforeCopy(); model.send(app) }
    }
}

@Composable
private fun RemoteList(model: AppViewModel, search: String, other: String, beforeCopy: () -> Unit) {
    val context = LocalContext.current
    var system by rememberSaveable { mutableStateOf(false) }
    var bring by remember { mutableStateOf<RemoteApp?>(null) }
    var remove by remember { mutableStateOf<RemoteApp?>(null) }
    val allowInstalls = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        bring?.let { if (context.packageManager.canRequestPackageInstalls()) { beforeCopy(); model.fetch(it) } }
        bring = null
    }

    when (val remote = model.remote) {
        Load.Loading -> Busy(stringResource(R.string.loading_other_apps))
        is Load.Failed -> Column(Modifier.fillMaxWidth().padding(24.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
            Text(problemText(remote.problem))
            FilledTonalButton({ model.loadRemote() }) { Text(stringResource(R.string.try_again)) }
        }
        is Load.Ready -> {
            val shown = remote.value.filter { it.system == system && (it.name.contains(search, true) || it.packageName.contains(search, true)) }
            LazyColumn(Modifier.fillMaxSize()) {
                item {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(!system, { system = false }, { Text(stringResource(R.string.installed_apps)) })
                        FilterChip(system, { system = true }, { Text(stringResource(R.string.system_apps)) })
                        Box(Modifier.weight(1f))
                        IconButton({ model.loadRemote() }) { Icon(Icons.Default.Refresh, stringResource(R.string.refresh)) }
                    }
                }
                items(shown, key = { it.packageName }) { app ->
                    var menu by remember { mutableStateOf(false) }
                    AppRow(model, app.name, app.packageName, app.packageName, { menu = true }) {
                        Box {
                            IconButton({ menu = true }) { Icon(Icons.Default.MoreVert, stringResource(R.string.options, app.name)) }
                            DropdownMenu(menu, { menu = false }) {
                                DropdownMenuItem({ Text(stringResource(R.string.open_and_see)) }, { menu = false; model.launchAndMirror(app) }, leadingIcon = { Icon(Icons.Default.OpenInNew, null) })
                                // A system app belongs to its own phone: neither copied nor removed.
                                DropdownMenuItem({ Text(stringResource(R.string.save_apk)) }, { menu = false; beforeCopy(); model.saveFrom(app) }, leadingIcon = { Icon(Icons.Default.Save, null) })
                                if (!app.system) {
                                    DropdownMenuItem({ Text(stringResource(R.string.bring)) }, { menu = false; bring = app }, leadingIcon = { Icon(Icons.Default.Download, null) })
                                    DropdownMenuItem({ Text(stringResource(R.string.uninstall)) }, { menu = false; remove = app }, leadingIcon = { Icon(Icons.Default.DeleteOutline, null) })
                                }
                            }
                        }
                    }
                }
                if (shown.isEmpty()) item { Empty(stringResource(R.string.no_apps)) }
            }
        }
    }

    bring?.let { app ->
        val allowed = context.packageManager.canRequestPackageInstalls()
        AlertDialog(
            onDismissRequest = { bring = null },
            title = { Text(stringResource(R.string.bring_title, app.name)) },
            text = { Text(stringResource(if (allowed) R.string.bring_text else R.string.bring_text_permission)) },
            confirmButton = {
                TextButton({
                    if (allowed) { beforeCopy(); model.fetch(app); bring = null }
                    else allowInstalls.launch(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.fromParts("package", context.packageName, null)))
                }) { Text(stringResource(if (allowed) R.string.bring_short else R.string.open_settings)) }
            },
            dismissButton = { TextButton({ bring = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    remove?.let { app ->
        Ask(stringResource(R.string.uninstall_title, app.name, other), stringResource(R.string.uninstall_text), stringResource(R.string.uninstall), { remove = null }) { model.uninstall(app) }
    }
}

@Composable
fun AppRow(model: AppViewModel, name: String, packageName: String, about: String, onClick: () -> Unit, modifier: Modifier = Modifier, trailing: @Composable () -> Unit) {
    val icon by produceState<ImageBitmap?>(null, packageName) { value = model.localApps.icon(packageName) }
    ListItem(
        modifier = modifier.clickable(onClick = onClick),
        leadingContent = {
            val shown = icon
            if (shown != null) Image(shown, null, Modifier.size(40.dp))
            // The other device does not hand out icons: only apps that this phone has too show theirs.
            else Box(Modifier.size(40.dp).background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(10.dp)), Alignment.Center) {
                Text(name.take(1).uppercase(), color = MaterialTheme.colorScheme.onSecondaryContainer, style = MaterialTheme.typography.titleMedium)
            }
        },
        headlineContent = { Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = { Text(about, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        trailingContent = trailing,
    )
}

@Composable
fun Ask(title: String, text: String, action: String, close: () -> Unit, confirm: () -> Unit) = AlertDialog(
    onDismissRequest = close,
    title = { Text(title) },
    text = { Text(text) },
    confirmButton = { TextButton({ close(); confirm() }) { Text(action) } },
    dismissButton = { TextButton(close) { Text(stringResource(R.string.cancel)) } },
)

@Composable
fun Busy(text: String) = Column(Modifier.fillMaxWidth().padding(32.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
    CircularProgressIndicator()
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
fun Empty(text: String) = Text(text, Modifier.fillMaxWidth().padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)

/** The name the person gives a device; empty goes back to its own. */
@Composable
fun RenameDialog(device: SavedDevice, close: () -> Unit, rename: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf(device.custom) }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(R.string.rename)) },
        text = {
            OutlinedTextField(
                text, { text = it.take(40) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(stringResource(R.string.rename_label)) },
                placeholder = { Text(device.name) }, supportingText = { Text(stringResource(R.string.rename_hint, device.name)) },
            )
        },
        confirmButton = { TextButton({ close(); rename(text) }) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(close) { Text(stringResource(R.string.cancel)) } },
    )
}
