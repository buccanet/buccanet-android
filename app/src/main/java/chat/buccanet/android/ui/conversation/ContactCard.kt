package chat.buccanet.android.ui.conversation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.ui.AiLabel
import chat.buccanet.android.ui.Avatar
import chat.buccanet.android.ui.Face
import chat.buccanet.android.ui.theme.Spacing
import uniffi.buccanet_ffi.ChatMessage
import uniffi.buccanet_ffi.DeviceKind
import uniffi.buccanet_ffi.SharedContact

/** The person ids of the person's contacts and its own, for contact cards to know whom Add still concerns. */
val LocalKnownPeople = staticCompositionLocalOf<Set<String>> { emptySet() }

/** What a contact card does: add the person shared, or open the direct chat with them. */
class ContactActions(val onAdd: (() -> Unit)?, val onMessage: () -> Unit)

/**
 * A contact someone shared: the person's face, name and kind, then Add while they are not a contact yet, and Message.
 * Only the person id, name and kind travel, which is what the sender chose to share.
 */
@Composable
fun ContactCard(contact: SharedContact, ink: Color, accent: Color, actions: ContactActions) {
    Column(
        Modifier.widthIn(min = 220.dp).testTag("contact-card"),
        verticalArrangement = Arrangement.spacedBy(Spacing.XS),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.M)) {
            Avatar(Face(contact.name, contact.kind, contact.personId), 40.dp)
            Text(contact.name, style = MaterialTheme.typography.titleMedium, color = ink, maxLines = 2)
            if (contact.kind == DeviceKind.AGENT) AiLabel()
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.S)) {
            actions.onAdd?.let { add ->
                TextButton(onClick = add, modifier = Modifier.testTag("contact-add")) {
                    Text(stringResource(R.string.contact_card_add), color = accent)
                }
            }
            TextButton(onClick = actions.onMessage, modifier = Modifier.testTag("contact-message")) {
                Text(stringResource(R.string.contact_card_message), color = accent)
            }
        }
    }
}

/** A message's contact card, with Add only while the person is neither a contact nor the person themself. */
@Composable
fun SharedContactCard(message: ChatMessage, ink: BubbleInk, handlers: MessageHandlers) {
    val contact = message.contact ?: return
    val known = contact.personId in LocalKnownPeople.current
    val actions = ContactActions(
        onAdd = if (known) null else ({ handlers.onAddShared(message) }),
        onMessage = { handlers.onMessagePerson(contact.personId) },
    )
    ContactCard(contact, ink.text, ink.accent, actions)
}
