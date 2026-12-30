package com.g2806.androidutilities.ui.screens

import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.g2806.androidutilities.AppViewModel
import com.g2806.androidutilities.R
import com.g2806.androidutilities.core.ControlMessages
import com.g2806.androidutilities.core.Keys
import com.g2806.androidutilities.mirror.MirrorSession
import com.g2806.androidutilities.mirror.MirrorState
import com.g2806.androidutilities.mirror.MirrorView
import com.g2806.androidutilities.ui.problemText

/** The other device, full screen. */
@Composable
fun MirrorScreen(model: AppViewModel) {
    val activity = LocalActivity.current
    DisposableEffect(activity) {
        val window = activity?.window
        val bars = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        bars?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            bars?.show(WindowInsetsCompat.Type.systemBars())
        }
    }
    LifecycleStartEffect(Unit) {
        if (model.session == null) model.resumeMirror()
        onStopOrDispose { model.pauseMirror() }
    }

    Box(Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding().imePadding()) {
        val session = model.session
        if (session != null) key(session) { Mirror(model, session) } else BackHandler { model.stopMirror() }
    }
}

@Composable
private fun Mirror(model: AppViewModel, session: MirrorSession) {
    val state by session.state.collectAsStateWithLifecycle()
    var view by remember { mutableStateOf<MirrorView?>(null) }
    // As if the other phone were in the hand: Back is its Back. The cross leaves.
    BackHandler { if (state is MirrorState.Live) session.send(ControlMessages.press(Keys.BACK)) else model.stopMirror() }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth > maxHeight
        val screen = @Composable { modifier: Modifier ->
            BoxWithConstraints(modifier, Alignment.Center) {
                when (val s = state) {
                    MirrorState.Connecting -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        CircularProgressIndicator()
                        Text(stringResource(R.string.mirror_connecting, model.device?.title.orEmpty()), color = Color.White)
                    }
                    is MirrorState.Ended -> Column(Modifier.padding(24.dp), Arrangement.spacedBy(16.dp), Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.mirror_ended), color = Color.White, textAlign = TextAlign.Center)
                        s.problem?.let { Text(problemText(it), color = Color.LightGray, textAlign = TextAlign.Center) }
                        Button({ model.resumeMirror() }) { Text(stringResource(R.string.try_again)) }
                        TextButton({ model.stopMirror() }) { Text(stringResource(R.string.close)) }
                    }
                    is MirrorState.Live -> {
                        val scale = minOf(maxWidth / s.width, maxHeight / s.height)
                        AndroidView(
                            factory = { MirrorView(it, session).also { v -> view = v } },
                            modifier = Modifier.size(scale * s.width, scale * s.height),
                            update = { it.setVideoSize(s.width, s.height) },
                        )
                    }
                }
            }
        }
        if (state !is MirrorState.Live) screen(Modifier.fillMaxSize())
        else if (wide) Row(Modifier.fillMaxSize()) {
            screen(Modifier.weight(1f).fillMaxHeight())
            Column(Modifier.fillMaxHeight(), Arrangement.SpaceBetween) {
                Control(Icons.Default.Close, R.string.close) { model.stopMirror() }
                Controls(model, session, { view })
            }
        } else Column(Modifier.fillMaxSize()) {
            // On top: below, they would be between the other phone's own buttons and this one's gestures.
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Control(Icons.Default.Close, R.string.close) { model.stopMirror() }
                Text(model.device?.title.orEmpty(), Modifier.weight(1f), color = Color.White, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Controls(model, session, { view })
            }
            screen(Modifier.weight(1f).fillMaxWidth())
        }
    }
}

@Composable
private fun Controls(model: AppViewModel, session: MirrorSession, view: () -> MirrorView?) {
    var menu by remember { mutableStateOf(false) }
    var screenOff by remember { mutableStateOf(model.settings.value?.screenOff == true) }
    fun press(key: Int) = session.send(ControlMessages.press(key))

    Control(Icons.AutoMirrored.Filled.ArrowBack, R.string.key_back) { press(Keys.BACK) }
    Control(Icons.Default.Home, R.string.key_home) { press(Keys.HOME) }
    Control(Icons.Default.ViewCarousel, R.string.key_recents) { press(Keys.APP_SWITCH) }
    Control(Icons.Default.Keyboard, R.string.keyboard) { view()?.showKeyboard() }
    Box {
        Control(Icons.Default.MoreVert, R.string.more) { menu = true }
        DropdownMenu(menu, { menu = false }) {
            @Composable fun entry(icon: ImageVector, text: Int, stays: Boolean = false, action: () -> Unit) =
                DropdownMenuItem({ Text(stringResource(text)) }, { if (!stays) menu = false; action() }, leadingIcon = { Icon(icon, null) })
            entry(Icons.Default.ContentCopy, R.string.copy_theirs) { session.send(ControlMessages.getClipboard(copy = true)) }
            entry(Icons.Default.ContentPaste, R.string.paste_mine) {
                view()?.myClipboard()?.let { session.send(ControlMessages.setClipboard(0, it, paste = true)) }
            }
            HorizontalDivider()
            // The menu stays: the volume takes more than one press.
            entry(Icons.AutoMirrored.Filled.VolumeUp, R.string.volume_up, stays = true) { press(Keys.VOLUME_UP) }
            entry(Icons.AutoMirrored.Filled.VolumeDown, R.string.volume_down, stays = true) { press(Keys.VOLUME_DOWN) }
            entry(Icons.Default.Notifications, R.string.notifications) { session.send(ControlMessages.expandNotifications()) }
            entry(Icons.Default.ScreenRotation, R.string.rotate) { session.send(ControlMessages.rotate()) }
            HorizontalDivider()
            entry(Icons.Default.Smartphone, if (screenOff) R.string.screen_on else R.string.screen_off) {
                session.send(ControlMessages.displayPower(screenOff))
                screenOff = !screenOff
            }
            entry(Icons.Default.PowerSettingsNew, R.string.key_power) { press(Keys.POWER) }
            HorizontalDivider()
            entry(Icons.Default.Mouse, R.string.capture_mouse) { view()?.captureMouse() }
        }
    }
}

@Composable
private fun Control(icon: ImageVector, name: Int, onClick: () -> Unit) = IconButton(onClick) { Icon(icon, stringResource(name), tint = Color.White) }
