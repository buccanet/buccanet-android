package chat.buccanet.android.ui.theme

import android.graphics.drawable.ColorDrawable
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.annotation.StyleRes
import androidx.compose.ui.graphics.toArgb
import chat.buccanet.android.R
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

/** The window theme of a preset, whose ground shows before Compose draws: in the starting window and behind it. */
@StyleRes
fun windowTheme(preset: Preset): Int = when (preset) {
    Preset.EVERYDAY -> R.style.Theme_Buccanet
    Preset.TERMINAL -> R.style.Theme_Buccanet_Terminal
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
    WindowGround(preset, palette)
    CompositionLocalProvider(LocalPreset provides preset, LocalAccents provides palette.accents) {
        MaterialTheme(
            colorScheme = palette.scheme,
            typography = if (terminal) TerminalType else EverydayType,
            shapes = if (terminal) TerminalShapes else EverydayShapes,
            content = content,
        )
    }
}

/**
 * The window takes the ground of the look now drawn, so nothing of another look shows when Compose draws late, and
 * from Android 13 the next starting window takes the preset's theme as well.
 */
@Composable
private fun WindowGround(preset: Preset, palette: Palette) {
    val activity = LocalActivity.current ?: return
    val ground = palette.scheme.background
    LaunchedEffect(activity, preset, ground) {
        activity.window.setBackgroundDrawable(ColorDrawable(ground.toArgb()))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            activity.splashScreen.setSplashScreenTheme(windowTheme(preset))
        }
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
