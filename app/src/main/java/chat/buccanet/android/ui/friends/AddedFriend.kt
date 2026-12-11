package chat.buccanet.android.ui.friends

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.ui.AiLabel
import chat.buccanet.android.ui.Avatar
import chat.buccanet.android.ui.contacts.ContactAvatarSize
import chat.buccanet.android.ui.face
import chat.buccanet.android.ui.theme.ActionButton
import chat.buccanet.android.ui.theme.Buccanet
import chat.buccanet.android.ui.theme.Spacing
import chat.buccanet.android.ui.theme.commandLabel
import kotlinx.coroutines.launch
import uniffi.buccanet_ffi.Contact
import uniffi.buccanet_ffi.DeviceKind

/** The friend just added: their face, the word that they are a contact, and Message to open the direct chat. */
@Composable
fun AddedFriend(session: Session, contact: Contact, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val terminal = Buccanet.terminal
    Surface(
        modifier.fillMaxWidth().testTag("friend-added"),
        shape = if (terminal) MaterialTheme.shapes.small else MaterialTheme.shapes.large,
        color = if (terminal) MaterialTheme.colorScheme.background else Buccanet.accents.joinCard,
        border = if (terminal) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)) else null,
    ) {
        Row(
            Modifier.padding(Spacing.L),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.M),
        ) {
            Avatar(contact.face(), ContactAvatarSize)
            Column(Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.S),
                ) {
                    Text(contact.name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                    if (contact.kind == DeviceKind.AGENT) AiLabel()
                }
                Note(stringResource(R.string.friends_added_note))
            }
            ActionButton(onClick = {
                scope.launch {
                    runCatching { session.people.openDirect(contact.personId) }
                        .onSuccess { room -> room?.let { onOpen(it.roomId) } }
                        .onFailure { session.fail(it) }
                }
            }, modifier = Modifier.testTag("message-friend")) {
                Text(commandLabel(stringResource(R.string.common_message)))
            }
        }
    }
}
