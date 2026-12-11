package chat.buccanet.android.ui.conversation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import chat.buccanet.android.ui.theme.Spacing

/**
 * What a conversation's sheets keep clear of: the sides and the navigation bar, so the last row
 * clears the gesture handle.
 */
val SheetInsets: WindowInsets
    @Composable get() = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)

/** The title atop a conversation's sheet, read as a heading by TalkBack. */
@Composable
fun SheetTitle(text: String) {
    val title = Modifier.padding(horizontal = Spacing.L).semantics { heading() }
    Text(text, title, style = MaterialTheme.typography.titleLarge)
}
