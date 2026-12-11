package chat.buccanet.android.ui.conversation

import android.content.res.Resources
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.ui.contacts.ContactPickRow
import chat.buccanet.android.ui.contacts.PickerNote
import chat.buccanet.android.ui.contacts.matching
import chat.buccanet.android.ui.theme.ActionButton
import chat.buccanet.android.ui.theme.Spacing
import chat.buccanet.android.ui.theme.commandLabel
import kotlinx.coroutines.launch
import uniffi.buccanet_ffi.Contact
import uniffi.buccanet_ffi.RoomInfo

/** The contacts a room can invite: not blocked, and not in the room already. */
fun invitable(contacts: List<Contact>, room: RoomInfo): List<Contact> {
    val inRoom = room.members.mapNotNull { it.personId }.toSet()
    return contacts.filter { !it.blocked && it.personId !in inRoom }
}

/**
 * The names of a list as a sentence writes them: `Gil, Ada and Noa`. [lastPair] joins the last two names, as
 * `%1$s and %2$s` does in English.
 */
fun listedNames(names: List<String>, lastPair: (String, String) -> String): String =
    if (names.size == 1) names[0] else lastPair(names.dropLast(1).joinToString(", "), names.last())

/** What the notice says once the invitations left: `Invitation sent to Gil.` */
fun invitedNotice(resources: Resources, names: List<String>): String {
    val listed = listedNames(names) { first, last -> resources.getString(R.string.members_names_last, first, last) }
    return resources.getQuantityString(R.plurals.members_invited_notice, names.size, listed)
}

/**
 * Add people: picks contacts, with a search over their names, and invites them into the room.
 * Each invitation waits in the person's sealed mailbox.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddPeopleSheet(session: Session, room: RoomInfo, title: String, onDismiss: () -> Unit) {
    val state by session.state.collectAsState()
    val candidates = invitable(state.contacts, room)
    var query by remember { mutableStateOf("") }
    var picked by remember { mutableStateOf(emptySet<String>()) }
    val picker = PeoplePicker(candidates, picked, onToggle = { id -> picked = picked.toggled(id) })
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentWindowInsets = { SheetInsets },
    ) {
        Column(
            Modifier.fillMaxWidth().padding(bottom = Spacing.L),
            verticalArrangement = Arrangement.spacedBy(Spacing.M),
        ) {
            SheetTitle(stringResource(R.string.members_add_people_title, title))
            if (candidates.isEmpty()) {
                val noContacts = state.contacts.isEmpty()
                PickerNote(
                    if (noContacts) R.string.members_add_people_no_contacts else R.string.members_add_people_all_in,
                )
                return@Column
            }
            OutlinedTextField(
                query,
                { query = it },
                Modifier.fillMaxWidth().padding(horizontal = Spacing.L).testTag("people-search"),
                label = { Text(stringResource(R.string.members_add_people_search)) },
                singleLine = true,
            )
            PickList(picker, matching(candidates, query), Modifier.weight(1f, fill = false))
            InviteButton(session, room, picker, onDone = onDismiss)
        }
    }
}

private fun Set<String>.toggled(id: String): Set<String> = if (id in this) this - id else this + id

/** The contacts on offer, the ones picked, and how a tap changes the pick. */
private class PeoplePicker(val candidates: List<Contact>, val picked: Set<String>, val onToggle: (String) -> Unit)

@Composable
private fun PickList(picker: PeoplePicker, shown: List<Contact>, modifier: Modifier) {
    if (shown.isEmpty()) {
        PickerNote(R.string.members_add_people_no_match)
        return
    }
    LazyColumn(modifier) {
        items(shown, key = { it.personId }) { contact ->
            ContactPickRow(contact, contact.personId in picker.picked, onToggle = { picker.onToggle(contact.personId) })
        }
    }
}

/** Invite, with the number picked; the sheet closes once the invitations left. */
@Composable
private fun InviteButton(session: Session, room: RoomInfo, picker: PeoplePicker, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current
    var busy by remember { mutableStateOf(false) }
    val chosen = picker.candidates.filter { it.personId in picker.picked }
    val label = if (chosen.size > 1) {
        pluralStringResource(R.plurals.members_invite_count, chosen.size, chosen.size)
    } else {
        stringResource(R.string.members_invite)
    }
    val invite = {
        busy = true
        scope.launch {
            runCatching { session.people.inviteContacts(room.roomId, chosen.map { it.personId }) }
                .onSuccess {
                    session.notify(invitedNotice(resources, chosen.map { it.name }))
                    onDone()
                }
                .onFailure {
                    session.fail(it)
                    busy = false
                }
        }
    }
    ActionButton(
        onClick = { invite() },
        enabled = chosen.isNotEmpty(),
        busy = busy,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.L).testTag("invite-picked"),
    ) { Text(commandLabel(label)) }
}
