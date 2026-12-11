package chat.buccanet.android.ui.wallpaper

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag

/** The share of the ink a bubble's time and ticks take, so they read as quieter than its text. */
private const val META_ALPHA = 0.78f

/**
 * How one room looks on this device: its wallpaper, and the fill and ink of the person's own bubbles when they chose a
 * colour (null keeps the theme's). On a wallpaper, the conversation draws date separators, the unread separator and
 * the lines of what happened on [chip], an opaque surface of the theme with [onChip] as ink, so they stay readable on
 * any wallpaper; bubbles are opaque already, and the reaction pills keep their opaque fills.
 */
class RoomLook(
    val wallpaper: Wallpaper,
    val dark: Boolean,
    val ownBubble: Color?,
    val onOwnBubble: Color?,
    val chip: Color,
    val onChip: Color,
) {
    /** The time and ticks inside the person's own bubble when its colour was chosen. */
    val ownMeta: Color? get() = onOwnBubble?.copy(alpha = META_ALPHA)

    /** True when a wallpaper sits behind the conversation, so separators need their chip. */
    val onWallpaper: Boolean get() = wallpaper != Wallpaper.NONE
}

/** The look of a room in the current theme from the person's choice; null when they chose nothing for it. */
@Composable
fun rememberRoomLook(store: WallpaperStore, roomId: String): RoomLook? {
    val choices by store.choices.collectAsState()
    val choice = choices[roomId] ?: return null
    return roomLook(choice)
}

/** The look a choice gives in the current theme, for the room and for the dialog's preview. */
@Composable
fun roomLook(choice: RoomChoice): RoomLook? {
    if (choice.wallpaper == Wallpaper.NONE && choice.bubble == BubbleColour.DEFAULT) return null
    val colors = MaterialTheme.colorScheme
    val dark = themeIsDark()
    val fill = choice.bubble.takeIf { it != BubbleColour.DEFAULT }?.fill(dark)
    return RoomLook(
        wallpaper = choice.wallpaper,
        dark = dark,
        ownBubble = fill,
        onOwnBubble = fill?.let(::inkFor),
        chip = colors.surfaceContainerHigh,
        onChip = colors.onSurface,
    )
}

/** True when the app's theme is dark, read from its ground, so wallpapers follow the preset as well as the system. */
@Composable
fun themeIsDark(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

/** The conversation over its room's wallpaper, or over the theme's ground when it has none. */
@Composable
fun RoomBackground(look: RoomLook?, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val painted = if (look != null && look.onWallpaper) {
        Modifier.drawBehind { paintWallpaper(look.wallpaper, look.dark) }.testTag("room-wallpaper")
    } else {
        Modifier
    }
    Box(modifier.then(painted), content = content)
}
