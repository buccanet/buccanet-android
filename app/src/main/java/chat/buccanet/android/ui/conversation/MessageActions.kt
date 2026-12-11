package chat.buccanet.android.ui.conversation

import android.content.ClipData
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import chat.buccanet.android.R
import kotlinx.coroutines.launch
import uniffi.buccanet_ffi.ChatMessage

/** What the actions of a message lead to. */
class MessageHandlers(
    val onReport: (ChatMessage) -> Unit,
    val onRetry: (ChatMessage) -> Unit,
    val onDiscard: (ChatMessage) -> Unit,
    val onCopied: () -> Unit,
)

/**
 * A message whose long press opens its actions: Copy, Select text, and Report message on the messages of others.
 * The press gives a light haptic tick and the message stays tinted while its menu is open. TalkBack offers the same
 * menu as the message's long press action. A message this phone could not read has no actions.
 */
@Composable
fun MessageActions(message: ChatMessage, handlers: MessageHandlers, content: @Composable () -> Unit) {
    if (message.unreadable) {
        content()
        return
    }
    var open by remember { mutableStateOf(false) }
    var selecting by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val label = stringResource(R.string.conversation_message_actions)
    val press = Modifier.longPressFirst {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        open = true
    }.semantics { onLongClick(label) { open = true; true } }
    val pressed = MaterialTheme.colorScheme.onSurface.copy(alpha = PRESSED_ALPHA)
    val tint = if (open) Modifier.background(pressed) else Modifier
    Box(press.then(tint).testTag("message")) {
        content()
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            MessageMenu(message, handlers, onSelect = { selecting = true }, onClose = { open = false })
        }
    }
    if (selecting) SelectTextDialog(message.text, onDismiss = { selecting = false })
}

/**
 * Opens the menu on a long press before the text under the finger sees the press, so holding a link opens the menu
 * and releasing it does not follow the link. A move past the touch slop leaves the gesture to scrolling.
 */
private fun Modifier.longPressFirst(onLongPress: () -> Unit): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val ended = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
            var still = true
            while (still) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
                val slop = viewConfiguration.touchSlop
                val moved = change != null && (change.position - down.position).getDistance() > slop
                still = change != null && change.pressed && !change.isConsumed && !moved
            }
        }
        if (ended != null) return@awaitEachGesture
        onLongPress()
        do {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            event.changes.forEach { it.consume() }
        } while (event.changes.any { it.pressed })
    }
}

/** The tint of a message while its menu is open. */
private const val PRESSED_ALPHA = 0.08f

@Composable
private fun MessageMenu(message: ChatMessage, handlers: MessageHandlers, onSelect: () -> Unit, onClose: () -> Unit) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    DropdownMenuItem(
        text = { Text(stringResource(R.string.conversation_copy)) },
        modifier = Modifier.testTag("message-copy"),
        onClick = {
            onClose()
            scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(null, message.text))) }
            // Android 13 and later confirm a copy themselves.
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) handlers.onCopied()
        },
    )
    DropdownMenuItem(
        text = { Text(stringResource(R.string.conversation_select_text)) },
        modifier = Modifier.testTag("message-select"),
        onClick = { onClose(); onSelect() },
    )
    if (!message.own) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.conversation_report_message)) },
            modifier = Modifier.testTag("message-report"),
            onClick = { onClose(); handlers.onReport(message) },
        )
    }
}

/** The text of one message with the system's selection handles, to copy a part of it. */
@Composable
private fun SelectTextDialog(text: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.conversation_done)) } },
        title = { Text(stringResource(R.string.conversation_select_text)) },
        text = {
            SelectionContainer(Modifier.testTag("selectable-text")) {
                Text(text, style = MaterialTheme.typography.bodyLarge)
            }
        },
    )
}
