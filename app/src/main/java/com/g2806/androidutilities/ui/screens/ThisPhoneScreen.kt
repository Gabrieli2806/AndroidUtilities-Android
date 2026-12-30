package com.g2806.androidutilities.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.text.format.Formatter
import com.g2806.androidutilities.AppViewModel
import com.g2806.androidutilities.Load
import com.g2806.androidutilities.R
import com.g2806.androidutilities.local.LocalShell
import com.g2806.androidutilities.local.ShizukuState
import com.g2806.androidutilities.ui.Page
import com.g2806.androidutilities.ui.openUrl

/** The utilities on this very phone. Saving an app needs nothing; the rest needs the shell that Shizuku gives. */
@Composable
fun ThisPhoneScreen(model: AppViewModel, modifier: Modifier, open: (ToolPage) -> Unit) {
    val context = LocalContext.current
    val shizuku by model.localShell.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var search by rememberSaveable { mutableStateOf("") }
    LifecycleResumeEffect(Unit) {
        model.localShell.refresh()
        model.loadLocal()
        onPauseOrDispose { }
    }
    Page(modifier) {
        Text(stringResource(R.string.on_this_phone), Modifier.padding(start = 16.dp, top = 20.dp, bottom = 8.dp), style = MaterialTheme.typography.headlineMedium)
        PrimaryTabRow(tab) {
            Tab(tab == 0, { tab = 0 }, text = { Text(stringResource(R.string.utilities)) })
            Tab(tab == 1, { tab = 1 }, text = { Text(stringResource(R.string.save_apk)) })
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (tab == 0) {
                if (shizuku == ShizukuState.READY) ToolsHome(model.localTools, null, open)
                else Box(Modifier.padding(16.dp)) {
                    when (shizuku) {
                        ShizukuState.NOT_INSTALLED -> Notice(stringResource(R.string.shizuku_missing), stringResource(R.string.shizuku_get)) { context.openUrl("https://shizuku.rikka.app/download/") }
                        ShizukuState.NOT_RUNNING -> Notice(stringResource(R.string.shizuku_stopped), stringResource(R.string.shizuku_open)) {
                            context.packageManager.getLaunchIntentForPackage(LocalShell.MANAGER)?.let(context::startActivity)
                        }
                        else -> Notice(stringResource(R.string.shizuku_ask), stringResource(R.string.allow)) { model.localShell.askPermission() }
                    }
                }
            } else androidx.compose.foundation.layout.Column {
                SearchBox(search) { search = it }
                when (val local = model.local) {
                    is Load.Ready -> LazyColumn(Modifier.fillMaxSize()) {
                        items(local.value.filter { it.name.contains(search, true) || it.packageName.contains(search, true) }, key = { it.packageName }) { app ->
                            AppRow(model, app.name, app.packageName, Formatter.formatShortFileSize(context, app.size), { model.transfers.save(app) }) {
                                Icon(Icons.Default.Save, stringResource(R.string.save_apk), tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    else -> Busy(stringResource(R.string.loading_apps))
                }
            }
        }
    }
}
