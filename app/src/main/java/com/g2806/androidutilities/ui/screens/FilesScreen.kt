package com.g2806.androidutilities.ui.screens

import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.g2806.androidutilities.AppViewModel
import com.g2806.androidutilities.Load
import com.g2806.androidutilities.R
import com.g2806.androidutilities.core.DeviceFiles
import com.g2806.androidutilities.core.RemoteFile
import com.g2806.androidutilities.tools.RemoteFiles
import com.g2806.androidutilities.ui.Page
import com.g2806.androidutilities.ui.problemText
import com.g2806.androidutilities.ui.rememberAskNotifications

/** The files of the other phone: go through its folders, bring the marked ones, and send others to the folder on screen. */
@Composable
fun FilesScreen(model: AppViewModel, files: RemoteFiles, modifier: Modifier, close: () -> Unit) {
    val context = LocalContext.current
    val askNotifications = rememberAskNotifications()
    var newestFirst by rememberSaveable { mutableStateOf(false) }
    // The picker can outlive this folder: what is picked goes to the one it was opened from.
    var target by rememberSaveable { mutableStateOf(files.folder) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            askNotifications()
            model.sendFiles(uris, target)
        }
    }
    LaunchedEffect(files) { files.start() }
    val back = { if (files.atRoot) close() else files.up() }
    BackHandler(onBack = back)

    val list = (files.content as? Load.Ready)?.value
    val shown = remember(list, newestFirst) {
        list.orEmpty().filterNot { it.hidden }.let { l -> if (newestFirst) l.sortedWith(compareByDescending<RemoteFile> { it.isFolder }.thenByDescending { it.modified }) else l }
    }

    Page(modifier) {
        ToolTitle(R.string.files, back) {
            IconButton({ newestFirst = !newestFirst }) {
                if (newestFirst) Icon(Icons.Default.SortByAlpha, stringResource(R.string.sort_by_name))
                else Icon(Icons.Default.Schedule, stringResource(R.string.sort_by_date))
            }
            IconButton({ files.load() }) { Icon(Icons.Default.Refresh, stringResource(R.string.refresh)) }
        }
        if (files.roots.size > 1) Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), Arrangement.spacedBy(8.dp)) {
            files.roots.forEach { root ->
                FilterChip(files.folder.startsWith(root), { files.open(root) }, { Text(if (root == DeviceFiles.HOME) stringResource(R.string.storage) else stringResource(R.string.memory_card)) })
            }
        }
        Text(
            files.folder, Modifier.padding(horizontal = 16.dp, vertical = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.StartEllipsis,
        )
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), Arrangement.spacedBy(8.dp)) {
            Button({ askNotifications(); model.bringFiles(files.folder, list.orEmpty().filter { it.name in files.marked }); files.marked = emptySet() }, Modifier.weight(1f), enabled = files.marked.isNotEmpty()) {
                Icon(Icons.Default.Download, null, Modifier.size(18.dp))
                Text(if (files.marked.isEmpty()) stringResource(R.string.bring_short) else stringResource(R.string.bring_count, files.marked.size), Modifier.padding(start = 8.dp), maxLines = 1)
            }
            FilledTonalButton({ target = files.folder; pick.launch(arrayOf("*/*")) }, Modifier.weight(1f), enabled = list != null) {
                Icon(Icons.Default.Upload, null, Modifier.size(18.dp))
                Text(stringResource(R.string.send_here), Modifier.padding(start = 8.dp), maxLines = 1)
            }
        }
        when (val content = files.content) {
            Load.Loading -> Busy(stringResource(R.string.loading_files))
            is Load.Failed -> Empty(problemText(content.problem))
            is Load.Ready -> when {
                content.value == null -> Empty(stringResource(R.string.folder_closed))
                shown.isEmpty() -> Empty(stringResource(R.string.folder_empty))
                else -> LazyColumn(Modifier.weight(1f)) {
                    items(shown, key = { it.name }) { f ->
                        val row = if (f.isFolder) Modifier.clickable { files.open(files.folder + f.name) }
                        else Modifier.toggleable(f.name in files.marked, role = Role.Checkbox) { on -> files.marked = if (on) files.marked + f.name else files.marked - f.name }
                        ListItem(
                            modifier = row,
                            leadingContent = {
                                if (f.isFolder) Icon(Icons.Default.Folder, null, tint = MaterialTheme.colorScheme.primary)
                                else Icon(Icons.AutoMirrored.Filled.InsertDriveFile, null)
                            },
                            headlineContent = { Text(f.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                            supportingContent = {
                                val date = DateUtils.formatDateTime(context, f.modified * 1000, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_SHOW_YEAR or DateUtils.FORMAT_ABBREV_ALL)
                                Text(if (f.isFolder) date else "${Formatter.formatShortFileSize(context, f.size)} · $date")
                            },
                            trailingContent = if (f.isFolder) null else ({ Checkbox(f.name in files.marked, null) }),
                        )
                    }
                }
            }
        }
    }
}
