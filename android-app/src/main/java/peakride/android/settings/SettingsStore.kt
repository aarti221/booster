package peakride.android.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * Durable, app-private settings. Every value is real: it is persisted and read back.
 * No setting here claims a capability the device does not have — this is only storage.
 */
object SettingsStore {
    private const val NAME = "peakride_settings"

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    fun getBoolean(context: Context, key: String, default: Boolean): Boolean =
        prefs(context).getBoolean(key, default)

    fun setBoolean(context: Context, key: String, value: Boolean) {
        prefs(context).edit().putBoolean(key, value).apply()
    }

    /** Writes a critical lifecycle marker synchronously before the UI transitions away. */
    fun setBooleanSync(context: Context, key: String, value: Boolean): Boolean =
        prefs(context).edit().putBoolean(key, value).commit()

    fun getString(context: Context, key: String, default: String): String =
        prefs(context).getString(key, default) ?: default

    fun setString(context: Context, key: String, value: String) {
        prefs(context).edit().putString(key, value).apply()
    }

    fun getFloat(context: Context, key: String, default: Float): Float =
        prefs(context).getFloat(key, default)

    fun setFloat(context: Context, key: String, value: Float) {
        prefs(context).edit().putFloat(key, value).apply()
    }

    fun all(context: Context): Map<String, *> = prefs(context).all

    /**
     * Clears every stored preference except the first-run marker, so a reset does not replay
     * onboarding. Returns the number of keys that were removed.
     */
    fun clearAll(context: Context): Int {
        val prefs = prefs(context)
        val keys = prefs.all.keys.filter { it != "onboarding.complete" }
        val editor = prefs.edit()
        keys.forEach { editor.remove(it) }
        editor.apply()
        return keys.size
    }
}

/** A persisted boolean setting, usable with `by` delegation in a Composable. */
@Composable
fun rememberSetting(key: String, default: Boolean): MutableState<Boolean> {
    val context = LocalContext.current
    val state = remember(key) { mutableStateOf(SettingsStore.getBoolean(context, key, default)) }
    LaunchedEffect(key, state.value) { SettingsStore.setBoolean(context, key, state.value) }
    return state
}

/** A persisted string setting, usable with `by` delegation in a Composable. */
@Composable
fun rememberSetting(key: String, default: String): MutableState<String> {
    val context = LocalContext.current
    val state = remember(key) { mutableStateOf(SettingsStore.getString(context, key, default)) }
    LaunchedEffect(key, state.value) { SettingsStore.setString(context, key, state.value) }
    return state
}

/** A persisted float setting, usable with `by` delegation in a Composable. */
@Composable
fun rememberSetting(key: String, default: Float): MutableState<Float> {
    val context = LocalContext.current
    val state = remember(key) { mutableStateOf(SettingsStore.getFloat(context, key, default)) }
    LaunchedEffect(key, state.value) { SettingsStore.setFloat(context, key, state.value) }
    return state
}
