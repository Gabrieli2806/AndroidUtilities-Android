package com.g2806.androidutilities.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.g2806.androidutilities.AppViewModel
import com.g2806.androidutilities.Load
import com.g2806.androidutilities.R
import com.g2806.androidutilities.Tab
import com.g2806.androidutilities.apps.Transfer
import com.g2806.androidutilities.data.AppSettings
import com.g2806.androidutilities.ui.screens.CleanupScreen
import com.g2806.androidutilities.ui.screens.DeviceScreen
import com.g2806.androidutilities.ui.screens.DevicesScreen
import com.g2806.androidutilities.ui.screens.FilesScreen
import com.g2806.androidutilities.ui.screens.LogScreen
import com.g2806.androidutilities.ui.screens.MirrorScreen
import com.g2806.androidutilities.ui.screens.SettingsScreen
import com.g2806.androidutilities.ui.screens.ThisPhoneScreen
import com.g2806.androidutilities.ui.screens.ToolPage
import com.g2806.androidutilities.ui.screens.TransferList

@Composable
fun AppRoot(model: AppViewModel, settings: AppSettings) {
    // Also behind the mirror: after a cut, the network knows the device's new port.
    val network = rememberLocalNetwork()
    LifecycleStartEffect(network.blocked) {
        if (!network.blocked) model.startDiscovery()
        onStopOrDispose { model.stopDiscovery() }
    }

    if (model.mirroring) {
        MirrorScreen(model)
        return
    }

    val transfers by model.transfers.items.collectAsStateWithLifecycle()
    // Android's own install dialog, as soon as the app has been copied and this app is on screen.
    val context = LocalContext.current
    val confirm = transfers.firstOrNull { it.state is Transfer.State.Confirm }
    LaunchedEffect(confirm?.id) { (confirm?.state as? Transfer.State.Confirm)?.let { context.startActivity(it.intent) } }

    val device = model.device
    val page = model.toolPage
    val back = {
        when {
            page != null -> model.toolPage = null
            device != null -> model.leaveDevice()
            else -> model.tab = Tab.DEVICES
        }
    }
    BackHandler(enabled = page != null || device != null || model.tab != Tab.DEVICES, back)

    Scaffold(
        bottomBar = {
            Column {
                TransferList(transfers, model.transfers)
                if (device == null && page == null) NavigationBar {
                    @Composable fun RowScope.item(tab: Tab, icon: ImageVector, text: Int) =
                        NavigationBarItem(model.tab == tab, { model.tab = tab }, { Icon(icon, null) }, label = { Text(stringResource(text), maxLines = 1) })
                    item(Tab.DEVICES, Icons.Default.Devices, R.string.nav_devices)
                    item(Tab.THIS_PHONE, Icons.Default.Smartphone, R.string.on_this_phone_short)
                    item(Tab.SETTINGS, Icons.Default.Settings, R.string.nav_settings)
                }
            }
        },
    ) { inset ->
        val modifier = Modifier.padding(inset)
        val tools = if (device != null) model.tools else if (model.tab == Tab.THIS_PHONE) model.localTools else null
        val files = model.files
        when {
            page == ToolPage.CLEANUP && tools != null ->
                CleanupScreen(model, tools, if (device != null) model::remoteName else model.localApps::label, modifier, back)
            page == ToolPage.LOG && tools != null -> LogScreen(tools, logApps(model, device != null), modifier, back)
            page == ToolPage.FILES && files != null -> FilesScreen(model, files, modifier) { model.toolPage = null }
            device != null -> DeviceScreen(model, device, modifier)
            model.tab == Tab.SETTINGS -> SettingsScreen(model, settings, modifier)
            model.tab == Tab.THIS_PHONE -> ThisPhoneScreen(model, modifier) { model.toolPage = it }
            else -> DevicesScreen(model, network, modifier)
        }
    }

    ProblemDialog(model)
}

/** The apps a log can be limited to: package and name. */
private fun logApps(model: AppViewModel, other: Boolean): List<Pair<String, String>> =
    if (other) (model.remote as? Load.Ready)?.value.orEmpty().map { it.packageName to it.name }
    else (model.local as? Load.Ready)?.value.orEmpty().map { it.packageName to it.name }
