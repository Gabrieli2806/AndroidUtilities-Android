package com.g2806.androidutilities.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.g2806.androidutilities.AppViewModel
import com.g2806.androidutilities.DeviceRow
import com.g2806.androidutilities.R
import com.g2806.androidutilities.core.Address
import com.g2806.androidutilities.core.QrPairing
import com.g2806.androidutilities.link.Failure
import com.g2806.androidutilities.link.Problem
import com.g2806.androidutilities.ui.LocalNetworkState
import com.g2806.androidutilities.ui.Page
import com.g2806.androidutilities.ui.problemText
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.launch

@Composable
fun DevicesScreen(model: AppViewModel, network: LocalNetworkState, modifier: Modifier) {
    val devices by model.devices.collectAsStateWithLifecycle()
    var forget by remember { mutableStateOf<DeviceRow?>(null) }
    var byAddress by rememberSaveable { mutableStateOf(false) }

    Page(modifier) {
        LazyColumn(Modifier.weight(1f).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { Text(stringResource(R.string.nav_devices), Modifier.padding(top = 20.dp, bottom = 6.dp), style = MaterialTheme.typography.headlineMedium) }
            if (network.blocked) item {
                Notice(stringResource(R.string.network_blocked), stringResource(if (network.opensSettings) R.string.open_settings else R.string.allow), network.fix)
            }
            items(devices, key = { it.serial }) { row -> DeviceCard(row, model.connecting == row.serial, { model.open(row) }, { forget = row }) }
            if (devices.isEmpty() && !network.blocked) item {
                Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(Modifier.size(28.dp))
                    Text(stringResource(R.string.looking), Modifier.padding(top = 16.dp), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.looking_hint), Modifier.padding(top = 6.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item {
                Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button({ model.pairing = true }, Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Add, null, Modifier.size(18.dp))
                        Text(stringResource(R.string.pair_new), Modifier.padding(start = 8.dp))
                    }
                    TextButton({ byAddress = true }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.connect_by_address)) }
                }
            }
        }
    }

    if (model.pairing) PairDialog(model)
    if (byAddress) AddressDialog({ byAddress = false }) { byAddress = false; model.connect(listOf(it)) }
    forget?.let { row ->
        AlertDialog(
            onDismissRequest = { forget = null },
            title = { Text(stringResource(R.string.forget_title, row.saved?.title.orEmpty())) },
            text = { Text(stringResource(R.string.forget_text)) },
            confirmButton = { TextButton({ model.forget(row.serial); forget = null }) { Text(stringResource(R.string.forget)) } },
            dismissButton = { TextButton({ forget = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
fun Notice(text: String, action: String, onClick: () -> Unit) = Card(Modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(text)
        FilledTonalButton(onClick) { Text(action) }
    }
}

@Composable
private fun DeviceCard(row: DeviceRow, connecting: Boolean, open: () -> Unit, forget: () -> Unit) {
    val saved = row.saved
    Card(open, Modifier.fillMaxWidth()) {
        ListItem(
            modifier = Modifier.alpha(if (row.online) 1f else 0.65f),
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            leadingContent = { Icon(Icons.Default.PhoneAndroid, null, Modifier.size(32.dp), tint = if (row.online) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant) },
            headlineContent = { Text(saved?.title ?: stringResource(R.string.new_device)) },
            supportingContent = {
                Text(
                    when {
                        !row.online -> stringResource(R.string.device_offline)
                        saved != null -> stringResource(R.string.device_about, saved.model, saved.android)
                        else -> stringResource(R.string.device_new_about, row.serial, row.found?.host.orEmpty())
                    },
                )
            },
            trailingContent = {
                if (connecting) CircularProgressIndicator(Modifier.size(24.dp))
                else if (saved != null) IconButton(forget) { Icon(Icons.Default.Close, stringResource(R.string.forget)) }
            },
        )
    }
}

/** Pairs with a new device: it announces itself while its own dialog with the code is open. */
@Composable
private fun PairDialog(model: AppViewModel) {
    // The QR first: nothing to type. The code is for a phone whose camera cannot see this screen.
    var byCode by rememberSaveable { mutableStateOf(false) }
    if (byCode) CodeDialog(model) { byCode = false } else QrDialog(model) { byCode = true }
}

@Composable
private fun QrDialog(model: AppViewModel, useCode: () -> Unit) {
    var qr by remember { mutableStateOf(QrPairing.create()) }
    var busy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<Problem?>(null) }
    LaunchedEffect(qr) {
        // The other phone announces itself with the name in the code once it has scanned it.
        val found = model.around.mapNotNull { a -> a.pair.firstOrNull { it.serial == qr.service } }.first()
        busy = true
        problem = null
        val failed = model.pair(found.addresses, qr.password)
        busy = false
        if (failed != null) {
            problem = failed
            qr = QrPairing.create()
        }
    }
    val image = remember(qr) { qrImage(qr.text) }
    AlertDialog(
        onDismissRequest = { if (!busy) model.pairing = false },
        title = { Text(stringResource(R.string.pair_new)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.pair_steps_qr))
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Image(image, stringResource(R.string.qr_code), Modifier.size(240.dp).clip(RoundedCornerShape(12.dp)))
                    if (busy) CircularProgressIndicator(Modifier.background(Color.White, CircleShape).padding(8.dp))
                }
                problem?.let {
                    Text(if (it.failure == Failure.WRONG_CODE) stringResource(R.string.qr_failed) else problemText(it), color = MaterialTheme.colorScheme.error)
                }
                if (busy) Text(stringResource(R.string.pairing_now)) else TextButton(useCode) { Text(stringResource(R.string.pair_with_code)) }
            }
        },
        confirmButton = { },
        dismissButton = { TextButton({ model.pairing = false }, enabled = !busy) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Dark on white with its margin whatever the theme is: a camera does not read it the other way. */
private fun qrImage(text: String): ImageBitmap {
    val side = 720
    val m = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, side, side)
    val pixels = IntArray(side * side) { if (m[it % side, it / side]) android.graphics.Color.BLACK else android.graphics.Color.WHITE }
    return Bitmap.createBitmap(pixels, side, side, Bitmap.Config.ARGB_8888).asImageBitmap()
}

@Composable
private fun CodeDialog(model: AppViewModel, useQr: () -> Unit) {
    val around by model.around.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    var typed by rememberSaveable { mutableStateOf("") }
    var typing by rememberSaveable { mutableStateOf(false) }
    var code by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<Problem?>(null) }

    val chosen = around.pair.firstOrNull { it.serial == picked } ?: around.pair.firstOrNull()
    val addresses = if (typing) Address.parse(typed)?.let(::listOf) else chosen?.addresses
    val names by model.devices.collectAsStateWithLifecycle()

    AlertDialog(
        onDismissRequest = { if (!busy) model.pairing = false },
        title = { Text(stringResource(R.string.pair_new)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.pair_steps))
                if (typing) {
                    OutlinedTextField(
                        typed, { typed = it; problem = null }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.address)) },
                        placeholder = { Text("192.168.1.27:37123") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    )
                } else if (around.pair.isEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(Modifier.size(20.dp))
                        Text(stringResource(R.string.pair_waiting), style = MaterialTheme.typography.bodyMedium)
                    }
                } else around.pair.forEach { f ->
                    Row(Modifier.fillMaxWidth().clickable { picked = f.serial }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(f == chosen, { picked = f.serial })
                        Column {
                            Text(names.firstOrNull { it.serial == f.serial }?.saved?.title ?: stringResource(R.string.new_device))
                            Text("${f.serial} · ${f.host}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                if (typing || around.pair.isNotEmpty()) OutlinedTextField(
                    code, { v -> code = v.filter(Char::isDigit).take(6); problem = null }, Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.code)) }, singleLine = true, enabled = !busy,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                )
                problem?.let { Text(problemText(it), color = MaterialTheme.colorScheme.error) }
                TextButton(useQr, enabled = !busy) { Text(stringResource(R.string.pair_with_qr)) }
                TextButton({ typing = !typing }) { Text(stringResource(if (typing) R.string.pair_search else R.string.pair_type_address)) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy && code.length == 6 && addresses != null,
                onClick = {
                    busy = true
                    scope.launch {
                        problem = try { model.pair(addresses!!, code) } finally { busy = false }
                        code = ""
                    }
                },
            ) { if (busy) CircularProgressIndicator(Modifier.size(18.dp)) else Text(stringResource(R.string.pair)) }
        },
        dismissButton = { TextButton({ model.pairing = false }) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun AddressDialog(close: () -> Unit, connect: (Address) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val address = Address.parse(text)
    AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(R.string.connect_by_address)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.address_hint))
                OutlinedTextField(
                    text, { text = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.address)) },
                    placeholder = { Text("192.168.1.27:42389") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
            }
        },
        confirmButton = { TextButton({ address?.let(connect) }, enabled = address != null) { Text(stringResource(R.string.connect)) } },
        dismissButton = { TextButton(close) { Text(stringResource(R.string.cancel)) } },
    )
}
