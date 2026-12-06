package chat.buccanet.android.ui.conversation

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics

/**
 * A message of someone else, whose long press opens its actions: Report message. TalkBack offers the same menu as
 * the message's long press action. A message of mine, or one this phone could not read, has no actions.
 */
@Composable
fun MessageActions(enabled: Boolean, onReport: () -> Unit, content: @Composable () -> Unit) {
    if (!enabled) {
        content()
        return
    }
    var open by remember { mutableStateOf(false) }
    val actions = Modifier.pointerInput(Unit) { detectTapGestures(onLongPress = { open = true }) }
        .semantics { onLongClick("Message actions") { open = true; true } }
    Box(actions.testTag("message")) {
        content()
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text("Report message") },
                modifier = Modifier.testTag("message-report"),
                onClick = {
                    open = false
                    onReport()
                },
            )
        }
    }
}
