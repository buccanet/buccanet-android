package chat.buccanet.android.ui.theme

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.core.content.edit
import chat.buccanet.android.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Lists the looks a person can pick under Appearance, each with the resource ids of its name and description. */
enum class Preset(@param:StringRes val label: Int, @param:StringRes val summary: Int) {
    EVERYDAY(R.string.appearance_everyday, R.string.appearance_everyday_summary),
    TERMINAL(R.string.appearance_terminal, R.string.appearance_terminal_summary),
}

/** Keeps the chosen preset across launches. A phone that never chose one shows Everyday. */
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

/** Provides the store to the Appearance entries of the room list and the conversation menus. */
val LocalAppearance = staticCompositionLocalOf<AppearanceStore> { error("BuccanetApp provides the appearance store") }
