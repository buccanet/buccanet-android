package chat.buccanet.android.ui.conversation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.ui.AiLabel
import chat.buccanet.android.ui.Avatar
import chat.buccanet.android.ui.contacts.PickerNote
import chat.buccanet.android.ui.contacts.matching
import chat.buccanet.android.ui.face
import chat.buccanet.android.ui.theme.Spacing
import uniffi.buccanet_ffi.Contact
import uniffi.buccanet_ffi.DeviceKind

/**
 * Shares a contact into the room: the person's contacts with a search, and a tap sends the one chosen as a card. Only
 * the person's id, name and kind are sent.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactShareSheet(session: Session, roomId: String, onDismiss: () -> Unit) {
    val state by session.state.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    val contacts = state.contacts.filter { !it.blocked }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        contentWindowInsets = { SheetInsets },
    ) {
        Column(
            Modifier.fillMaxWidth().padding(bottom = Spacing.L),
            verticalArrangement = Arrangement.spacedBy(Spacing.M),
        ) {
            SheetTitle(stringResource(R.string.contact_share_title))
            if (contacts.isEmpty()) {
                PickerNote(R.string.members_add_people_no_contacts)
                return@Column
            }
            OutlinedTextField(
                query,
                { query = it },
                Modifier.fillMaxWidth().padding(horizontal = Spacing.L).testTag("contact-share-search"),
                label = { Text(stringResource(R.string.members_add_people_search)) },
                singleLine = true,
            )
            val shown = matching(contacts, query)
            if (shown.isEmpty()) {
                PickerNote(R.string.members_add_people_no_match)
                return@Column
            }
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items(shown, key = { it.personId }) { contact ->
                    ShareRow(contact) {
                        onDismiss()
                        session.launch { session.people.shareContact(roomId, contact.personId) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShareRow(contact: Contact, onShare: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onShare)
            .padding(horizontal = Spacing.L, vertical = Spacing.S).testTag("contact-share-row"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.M),
    ) {
        Avatar(contact.face(), 40.dp)
        Text(contact.name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
        if (contact.kind == DeviceKind.AGENT) AiLabel()
    }
}
