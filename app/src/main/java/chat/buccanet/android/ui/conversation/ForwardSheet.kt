package chat.buccanet.android.ui.conversation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.ui.displayName
import chat.buccanet.android.ui.theme.ActionButton
import chat.buccanet.android.ui.theme.Spacing
import uniffi.buccanet_ffi.ChatMessage
import uniffi.buccanet_ffi.RoomInfo
import uniffi.buccanet_ffi.TransferState

/**
 * Whether this phone holds every attachment of a message, which forwarding sends again: the person's own always stay
 * on it, and another member's arrive once opened.
 */
fun attachmentsHere(message: ChatMessage): Boolean =
    message.own || message.attachments.all { it.state == TransferState.READY }

/**
 * Forwards messages: the rooms the person may write in, most recent first, with a search over their names and as many
 * as wanted ticked. Photos, videos and files go with their caption; one not on this phone yet holds the send back and
 * the sheet says why. The send button names how many rooms, so nothing leaves by mistake.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForwardSheet(session: Session, messages: List<ChatMessage>, onDismiss: () -> Unit) {
    val state by session.state.collectAsState()
    val query = rememberTextFieldState()
    var chosen by rememberSaveable { mutableStateOf(emptySet<String>()) }
    val untitled = stringResource(R.string.rooms_untitled)
    val name = { room: RoomInfo -> room.displayName(state.contacts) ?: untitled }
    val words = query.text.toString().trim()
    val rooms = state.rooms.filter { it.mayWrite && !it.archived }
        .filter { words.isEmpty() || name(it).contains(words, ignoreCase = true) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        contentWindowInsets = { SheetInsets },
    ) {
        SheetTitle(pluralStringResource(R.plurals.forward_title, messages.size, messages.size))
        val here = messages.all(::attachmentsHere)
        if (!here) {
            Text(
                stringResource(R.string.forward_not_here),
                Modifier.padding(horizontal = Spacing.L).testTag("forward-not-here"),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        OutlinedTextField(
            state = query,
            modifier = Modifier.fillMaxWidth().padding(Spacing.L).testTag("forward-search"),
            placeholder = { Text(stringResource(R.string.forward_search)) },
            leadingIcon = { Icon(painterResource(R.drawable.ic_search), null) },
            lineLimits = TextFieldLineLimits.SingleLine,
        )
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
            items(rooms, key = { it.roomId }) { room ->
                RoomChoice(name(room), room.roomId in chosen) {
                    chosen = if (room.roomId in chosen) chosen - room.roomId else chosen + room.roomId
                }
            }
        }
        ActionButton(
            onClick = {
                val targets = chosen.toList()
                onDismiss()
                session.launch { session.changes.forward(messages, targets) }
            },
            enabled = chosen.isNotEmpty() && here,
            modifier = Modifier.fillMaxWidth().padding(Spacing.L).testTag("forward-send"),
        ) { Text(pluralStringResource(R.plurals.forward_send, chosen.size, chosen.size)) }
    }
}

@Composable
private fun RoomChoice(name: String, checked: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Checkbox, onValueChange = { onToggle() })
            .padding(horizontal = Spacing.L, vertical = Spacing.S).testTag("forward-room"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.M),
    ) {
        Checkbox(checked, onCheckedChange = null)
        Text(name, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
    }
}
