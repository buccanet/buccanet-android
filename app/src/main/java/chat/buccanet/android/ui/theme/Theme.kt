package chat.buccanet.android.ui.theme

import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

private val LocalPreset = staticCompositionLocalOf { Preset.EVERYDAY }
private val LocalAccents = staticCompositionLocalOf { EverydayLight.accents }

/** The preset and accents of the screen being drawn, next to MaterialTheme's roles. */
object Buccanet {
    val preset: Preset
        @Composable @ReadOnlyComposable
        get() = LocalPreset.current

    val terminal: Boolean
        @Composable @ReadOnlyComposable
        get() = LocalPreset.current == Preset.TERMINAL

    val accents: Accents
        @Composable @ReadOnlyComposable
        get() = LocalAccents.current
}

/** A preset's palette; Everyday follows the phone's dark setting and Terminal is always dark. */
fun palette(preset: Preset, systemDark: Boolean): Palette = when (preset) {
    Preset.EVERYDAY -> if (systemDark) EverydayDark else EverydayLight
    Preset.TERMINAL -> Terminal
}

@Composable
fun BuccanetTheme(preset: Preset, content: @Composable () -> Unit) {
    val palette = palette(preset, isSystemInDarkTheme())
    val terminal = preset == Preset.TERMINAL
    SystemBars(dark = palette == EverydayDark || terminal)
    CompositionLocalProvider(LocalPreset provides preset, LocalAccents provides palette.accents) {
        MaterialTheme(
            colorScheme = palette.scheme,
            typography = if (terminal) TerminalType else EverydayType,
            shapes = if (terminal) TerminalShapes else EverydayShapes,
            content = content,
        )
    }
}

/** The status and navigation bar icons follow the preset's ground, which Terminal keeps dark on a light phone. */
@Composable
private fun SystemBars(dark: Boolean) {
    val activity = LocalActivity.current as? ComponentActivity ?: return
    LaunchedEffect(activity, dark) {
        val transparent = android.graphics.Color.TRANSPARENT
        val style = if (dark) SystemBarStyle.dark(transparent) else SystemBarStyle.light(transparent, transparent)
        activity.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }
}
