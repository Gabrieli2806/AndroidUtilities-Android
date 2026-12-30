package com.g2806.androidutilities.ui.screens

import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.g2806.androidutilities.AppViewModel
import com.g2806.androidutilities.BuildConfig
import com.g2806.androidutilities.R
import com.g2806.androidutilities.data.AppSettings
import com.g2806.androidutilities.data.ThemeMode
import com.g2806.androidutilities.ui.Page
import com.g2806.androidutilities.ui.SectionTitle
import com.g2806.androidutilities.ui.openUrl
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(model: AppViewModel, settings: AppSettings, modifier: Modifier) {
    val repository = model.settingsRepository
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    fun save(block: suspend () -> Unit) { scope.launch { block() } }

    Page(modifier.verticalScroll(rememberScrollState())) {
        Text(stringResource(R.string.nav_settings), Modifier.padding(start = 16.dp, top = 20.dp), style = MaterialTheme.typography.headlineMedium)

        SectionTitle(stringResource(R.string.settings_screen))
        Choice(
            stringResource(R.string.video_size), stringResource(R.string.video_size_about),
            listOf(1024 to "1024", 1600 to "1600", 0 to stringResource(R.string.video_size_full)), settings.maxSize,
        ) { save { repository.setMaxSize(it) } }
        Choice(
            stringResource(R.string.video_quality), stringResource(R.string.video_quality_about),
            listOf(4 to stringResource(R.string.megabits, 4), 8 to stringResource(R.string.megabits, 8), 16 to stringResource(R.string.megabits, 16)), settings.megabits,
        ) { save { repository.setMegabits(it) } }
        Toggle(stringResource(R.string.screen_off_start), stringResource(R.string.screen_off_start_about), settings.screenOff) { save { repository.setScreenOff(it) } }
        Toggle(stringResource(R.string.share_clipboard), stringResource(R.string.share_clipboard_about), settings.shareClipboard) { save { repository.setShareClipboard(it) } }

        SectionTitle(stringResource(R.string.settings_look))
        Choice(
            stringResource(R.string.theme), null,
            listOf(ThemeMode.SYSTEM to stringResource(R.string.theme_system), ThemeMode.LIGHT to stringResource(R.string.theme_light), ThemeMode.DARK to stringResource(R.string.theme_dark)),
            settings.theme,
        ) { save { repository.setTheme(it) } }
        if (Build.VERSION.SDK_INT >= 31) Toggle(stringResource(R.string.dynamic_color), stringResource(R.string.dynamic_color_about), settings.dynamicColor) { save { repository.setDynamicColor(it) } }

        SectionTitle(stringResource(R.string.about))
        ListItem(
            leadingContent = { Image(painterResource(R.drawable.ic_about), null, Modifier.size(48.dp)) },
            headlineContent = { Text(stringResource(R.string.app_name)) },
            supportingContent = { Text(stringResource(R.string.version, BuildConfig.VERSION_NAME) + "\n" + stringResource(R.string.created_by)) },
        )
        Link(stringResource(R.string.discord), stringResource(R.string.discord_about)) { context.openUrl("https://discord.gg/s5w2HEGvdX") }
        Link(stringResource(R.string.more_apps), stringResource(R.string.more_apps_about)) { context.openUrl("https://g2806.net/apps") }
        Link(stringResource(R.string.licences), stringResource(R.string.licences_about)) { context.openUrl("https://github.com/Genymobile/scrcpy") }
    }
}

@Composable
private fun Link(title: String, about: String, open: () -> Unit) =
    ListItem(modifier = Modifier.clickable(onClick = open), headlineContent = { Text(title) }, supportingContent = { Text(about) })

@Composable
private fun Toggle(title: String, about: String, on: Boolean, change: (Boolean) -> Unit) = ListItem(
    modifier = Modifier.toggleable(on, role = Role.Switch, onValueChange = change),
    headlineContent = { Text(title) },
    supportingContent = { Text(about) },
    trailingContent = { Switch(on, null) },
)

@Composable
private fun <T> Choice(title: String, about: String?, options: List<Pair<T, String>>, chosen: T, choose: (T) -> Unit) {
    ListItem(headlineContent = { Text(title) }, supportingContent = about?.let { { Text(it) } })
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp), Arrangement.Start) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            options.forEachIndexed { i, (value, name) ->
                SegmentedButton(value == chosen, { choose(value) }, SegmentedButtonDefaults.itemShape(i, options.size)) { Text(name, maxLines = 1) }
            }
        }
    }
}
