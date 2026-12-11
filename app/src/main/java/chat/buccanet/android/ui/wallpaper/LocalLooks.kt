package chat.buccanet.android.ui.wallpaper

import androidx.compose.runtime.staticCompositionLocalOf

/** The app's store of room wallpapers and bubble colours, kept on this device. */
val LocalWallpapers = staticCompositionLocalOf<WallpaperStore?> { null }

/** The look of the room on screen: its wallpaper, the person's bubble colour, and the chips over the wallpaper. */
val LocalRoomLook = staticCompositionLocalOf<RoomLook?> { null }
