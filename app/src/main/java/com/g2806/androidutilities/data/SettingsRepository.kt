package com.g2806.androidutilities.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.g2806.androidutilities.core.MirrorOptions
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

private val Context.store: DataStore<Preferences> by preferencesDataStore(name = "settings")

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** A device this phone has been connected to. */
data class SavedDevice(
    val serial: String,
    /** The one in its own settings. */
    val name: String,
    val model: String,
    val android: String,
    val host: String,
    val port: Int,
    /** The one the person gave it here; empty for none. */
    val custom: String = "",
) {
    val title get() = custom.ifEmpty { name }
}

data class AppSettings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val maxSize: Int = 1600,
    val megabits: Int = 8,
    val screenOff: Boolean = false,
    val shareClipboard: Boolean = true,
) {
    val mirror get() = MirrorOptions(maxSize = maxSize, bitRate = megabits * 1_000_000, shareClipboard = shareClipboard)
}

class SettingsRepository(context: Context) {
    private val store = context.applicationContext.store

    private object Keys {
        val THEME = stringPreferencesKey("theme_mode")
        val DYNAMIC = booleanPreferencesKey("dynamic_color")
        val MAX_SIZE = intPreferencesKey("mirror_max_size")
        val MEGABITS = intPreferencesKey("mirror_megabits")
        val SCREEN_OFF = booleanPreferencesKey("mirror_screen_off")
        val CLIPBOARD = booleanPreferencesKey("share_clipboard")
        val DEVICES = stringPreferencesKey("devices")
    }

    private val data = store.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }

    val settings: Flow<AppSettings> = data.map { p ->
        AppSettings(
            theme = ThemeMode.entries.firstOrNull { it.name == p[Keys.THEME] } ?: ThemeMode.SYSTEM,
            dynamicColor = p[Keys.DYNAMIC] ?: true,
            maxSize = p[Keys.MAX_SIZE] ?: 1600,
            megabits = p[Keys.MEGABITS] ?: 8,
            screenOff = p[Keys.SCREEN_OFF] ?: false,
            shareClipboard = p[Keys.CLIPBOARD] ?: true,
        )
    }.distinctUntilChanged()

    val devices: Flow<List<SavedDevice>> = data.map { read(it[Keys.DEVICES]) }.distinctUntilChanged()

    suspend fun setTheme(v: ThemeMode) { store.edit { it[Keys.THEME] = v.name } }
    suspend fun setDynamicColor(v: Boolean) { store.edit { it[Keys.DYNAMIC] = v } }
    suspend fun setMaxSize(v: Int) { store.edit { it[Keys.MAX_SIZE] = v } }
    suspend fun setMegabits(v: Int) { store.edit { it[Keys.MEGABITS] = v } }
    suspend fun setScreenOff(v: Boolean) { store.edit { it[Keys.SCREEN_OFF] = v } }

    suspend fun setShareClipboard(v: Boolean) { store.edit { it[Keys.CLIPBOARD] = v } }

    /** Remembers [device], the last one used first. */
    suspend fun remember(device: SavedDevice) {
        store.edit { p ->
            val known = read(p[Keys.DEVICES])
            val custom = known.firstOrNull { it.serial == device.serial }?.custom.orEmpty()
            p[Keys.DEVICES] = write(listOf(device.copy(custom = custom)) + known.filter { it.serial != device.serial })
        }
    }

    suspend fun rename(serial: String, custom: String) {
        store.edit { p -> p[Keys.DEVICES] = write(read(p[Keys.DEVICES]).map { if (it.serial == serial) it.copy(custom = custom.trim()) else it }) }
    }

    suspend fun forget(serial: String) {
        store.edit { p -> p[Keys.DEVICES] = write(read(p[Keys.DEVICES]).filter { it.serial != serial }) }
    }

    private fun read(json: String?): List<SavedDevice> = try {
        val a = JSONArray(json ?: "[]")
        List(a.length()) { i ->
            val o = a.getJSONObject(i)
            SavedDevice(o.getString("serial"), o.getString("name"), o.optString("model"), o.optString("android"), o.optString("host"), o.optInt("port"), o.optString("custom"))
        }
    } catch (_: JSONException) {
        emptyList()
    }

    private fun write(devices: List<SavedDevice>) = JSONArray(
        devices.map { JSONObject(mapOf("serial" to it.serial, "name" to it.name, "model" to it.model, "android" to it.android, "host" to it.host, "port" to it.port, "custom" to it.custom)) },
    ).toString()
}
