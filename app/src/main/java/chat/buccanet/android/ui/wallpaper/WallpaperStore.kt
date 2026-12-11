package chat.buccanet.android.ui.wallpaper

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/** What the person chose for one room: its wallpaper and the colour of their own bubbles. */
data class RoomChoice(val wallpaper: Wallpaper = Wallpaper.NONE, val bubble: BubbleColour = BubbleColour.DEFAULT)

/**
 * The wallpaper and bubble colour of each room, kept on this device only, in the app's preferences. A choice belongs
 * to its room alone and never changes another room.
 */
class WallpaperStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val mutable = MutableStateFlow(read())

    /** Every room's choice by room id; a room missing from it keeps the theme. */
    val choices: StateFlow<Map<String, RoomChoice>> = mutable

    fun choice(roomId: String): RoomChoice = mutable.value[roomId] ?: RoomChoice()

    fun set(roomId: String, choice: RoomChoice) {
        prefs.edit {
            putString("$roomId/$WALLPAPER", choice.wallpaper.id)
            putString("$roomId/$BUBBLE", choice.bubble.id)
        }
        mutable.update { it + (roomId to choice) }
    }

    private fun read(): Map<String, RoomChoice> {
        val rooms = prefs.all.keys.map { it.substringBeforeLast('/') }.toSet()
        return rooms.associateWith { room ->
            RoomChoice(
                Wallpaper.of(prefs.getString("$room/$WALLPAPER", null)),
                BubbleColour.of(prefs.getString("$room/$BUBBLE", null)),
            )
        }
    }

    private companion object {
        const val PREFS = "room_looks"
        const val WALLPAPER = "wallpaper"
        const val BUBBLE = "bubble"
    }
}
