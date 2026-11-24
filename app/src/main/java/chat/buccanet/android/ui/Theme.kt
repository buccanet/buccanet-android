package chat.buccanet.android.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** One signal accent; agents get a cool blue, people the signal green. */
val Signal = Color(0xFF9ED11A)
val AgentBlue = Color(0xFF5CA9F2)

@Composable
fun BuccanetTheme(content: @Composable () -> Unit) {
    val colors = if (isSystemInDarkTheme()) {
        darkColorScheme(primary = Signal, onPrimary = Color(0xFF1A2200), background = Color(0xFF0D0F12), surface = Color(0xFF14171C))
    } else {
        lightColorScheme(primary = Color(0xFF4E6B00), onPrimary = Color.White)
    }
    MaterialTheme(colorScheme = colors, content = content)
}
