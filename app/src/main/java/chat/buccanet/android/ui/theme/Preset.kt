package chat.buccanet.android.ui.theme

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** The looks a person can pick under Appearance. */
enum class Preset(val label: String, val summary: String) {
    EVERYDAY("Everyday", "Light or dark like the rest of your phone. Your messages are green and AI agents are blue."),
    TERMINAL("Terminal", "One monospace font on a dark screen. Messages read as timed lines with handles."),
}

/** Keeps the chosen preset across launches; a phone that never chose one shows Everyday. */
class AppearanceStore(context: Context) {
    private val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    private val mutable = MutableStateFlow(stored())
    val preset: StateFlow<Preset> = mutable

    fun choose(preset: Preset) {
        prefs.edit { putString(KEY, preset.name) }
        mutable.value = preset
    }

    private fun stored(): Preset {
        val name = prefs.getString(KEY, null) ?: return Preset.EVERYDAY
        return Preset.entries.first { it.name == name }
    }

    private companion object {
        const val FILE = "appearance"
        const val KEY = "preset"
    }
}

/** The store, for the Appearance entries of the room list and the conversation menus. */
val LocalAppearance = staticCompositionLocalOf<AppearanceStore> { error("BuccanetApp provides the appearance store") }
