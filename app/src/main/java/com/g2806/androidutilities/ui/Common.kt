package com.g2806.androidutilities.ui

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.g2806.androidutilities.AppViewModel
import com.g2806.androidutilities.R
import com.g2806.androidutilities.link.Failure
import com.g2806.androidutilities.link.LocalNetwork
import com.g2806.androidutilities.link.Problem

/** The page column: centred, and no wider than what is comfortable to read on a tablet or an open foldable. */
@Composable
fun Page(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 720.dp).fillMaxWidth(), content = content)
    }
}

@Composable
fun SectionTitle(text: String) = Text(
    text,
    Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp).semantics { heading() },
    style = MaterialTheme.typography.titleSmall,
    color = MaterialTheme.colorScheme.primary,
)

@Composable
fun problemText(p: Problem): String = when (p.failure) {
    Failure.UNREACHABLE -> stringResource(R.string.problem_unreachable)
    Failure.NOT_PAIRED -> stringResource(R.string.problem_not_paired)
    Failure.WRONG_CODE -> stringResource(R.string.problem_wrong_code)
    Failure.OTHER -> stringResource(R.string.problem_other, p.detail)
}

@Composable
fun ProblemDialog(model: AppViewModel) {
    val p = model.problem ?: return
    val close = { model.problem = null }
    val pair = p.failure == Failure.NOT_PAIRED
    AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(if (pair) R.string.problem_not_paired_title else R.string.problem_title)) },
        text = { Text(problemText(p)) },
        confirmButton = {
            if (pair) TextButton({ close(); model.leaveDevice(); model.pairing = true }) { Text(stringResource(R.string.pair)) }
            else TextButton(close) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = if (pair) ({ TextButton(close) { Text(stringResource(R.string.cancel)) } }) else null,
    )
}

fun Context.openUrl(url: String) {
    try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (_: ActivityNotFoundException) { }
}

/** Asks for notifications, once Android allows it. Only for the progress of a long copy; it works the same without them. */
@Composable
fun rememberAskNotifications(): () -> Unit {
    val context = LocalContext.current
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    return {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            ask.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}

/** Whether Android blocks the local network, and what asks for it: its prompt, or the app's settings once that no longer shows. */
class LocalNetworkState(val blocked: Boolean, val opensSettings: Boolean, val fix: () -> Unit)

@Composable
fun rememberLocalNetwork(): LocalNetworkState {
    val context = LocalContext.current
    val activity: Activity? = LocalActivity.current
    var blocked by remember { mutableStateOf(LocalNetwork.blocked(context)) }
    var refused by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        blocked = LocalNetwork.blocked(context)
        onPauseOrDispose { }
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        blocked = !granted
        refused = !granted && activity?.shouldShowRequestPermissionRationale(LocalNetwork.PERMISSION) != true
    }
    return LocalNetworkState(blocked, refused) {
        if (refused) context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
        else ask.launch(LocalNetwork.PERMISSION)
    }
}
