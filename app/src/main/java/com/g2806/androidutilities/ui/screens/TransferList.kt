package com.g2806.androidutilities.ui.screens

import android.text.format.Formatter
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.g2806.androidutilities.R
import com.g2806.androidutilities.apps.Transfer
import com.g2806.androidutilities.apps.Transfers
import com.g2806.androidutilities.core.InstallProblem
import com.g2806.androidutilities.ui.problemText

/** The copies going on and how the last ones ended, above the bottom of every page. */
@Composable
fun TransferList(items: List<Transfer>, transfers: Transfers) {
    if (items.isEmpty()) return
    val scroll = rememberLazyListState()
    val newest = items.last().id
    LaunchedEffect(newest) { scroll.scrollToItem(0) }
    Surface(tonalElevation = 3.dp) {
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 220.dp).navigationBarsPadding(), scroll) {
            items(items.asReversed(), key = { it.id }) { TransferRow(it, transfers) }
        }
    }
}

@Composable
private fun TransferRow(t: Transfer, transfers: Transfers) = Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
    val context = LocalContext.current
    val state = t.state
    val percent = if (t.total > 0) (t.done * 100 / t.total).toInt() else 0
    Column(Modifier.weight(1f)) {
        Text(stringResource(t.text, t.name, t.device), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            when (state) {
                Transfer.State.Waiting -> stringResource(R.string.transfer_waiting)
                Transfer.State.Copying -> if (t.total > 0) stringResource(R.string.transfer_copying, percent)
                    else stringResource(R.string.transfer_copying_size, Formatter.formatShortFileSize(context, t.done))
                Transfer.State.Installing -> stringResource(R.string.transfer_installing)
                is Transfer.State.Confirm -> stringResource(R.string.transfer_confirm)
                Transfer.State.Done -> stringResource(
                    when (t.kind) {
                        Transfer.Kind.SEND, Transfer.Kind.BRING -> R.string.transfer_done
                        Transfer.Kind.SAVE -> R.string.transfer_saved
                        Transfer.Kind.SEND_FILE -> R.string.transfer_sent
                        Transfer.Kind.BRING_FILE -> R.string.transfer_brought
                    },
                )
                is Transfer.State.Failed -> failureText(state)
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (state is Transfer.State.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (state == Transfer.State.Copying && t.total > 0) LinearProgressIndicator({ percent / 100f }, Modifier.fillMaxWidth().padding(top = 6.dp))
        else if (state == Transfer.State.Copying || state == Transfer.State.Installing) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 6.dp))
    }
    if (state is Transfer.State.Confirm) TextButton({ context.startActivity(state.intent) }) { Text(stringResource(R.string.install)) }
    IconButton({ if (t.active) transfers.cancel(t.id) else transfers.dismiss(t.id) }) {
        Icon(Icons.Default.Close, stringResource(if (t.active) R.string.cancel else R.string.dismiss))
    }
}

@Composable
private fun failureText(f: Transfer.State.Failed): String {
    val text = when (f.refused?.problem) {
        InstallProblem.DOWNGRADE -> R.string.refused_downgrade
        InstallProblem.SIGNATURE -> R.string.refused_signature
        InstallProblem.STORAGE -> R.string.refused_storage
        InstallProblem.ANDROID_VERSION -> R.string.refused_android
        InstallProblem.NOT_FOR_DEVICE -> R.string.refused_device
        InstallProblem.BLOCKED -> R.string.refused_blocked
        InstallProblem.INVALID_APK -> R.string.refused_invalid
        InstallProblem.OTHER -> return stringResource(R.string.refused_other, f.problem.detail)
        null -> return stringResource(R.string.transfer_failed, problemText(f.problem))
    }
    return stringResource(text)
}
