package chat.buccanet.android.ui.conversation

import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.ui.AiLabel
import chat.buccanet.android.ui.Avatar
import chat.buccanet.android.ui.face
import chat.buccanet.android.ui.theme.ActionButton
import chat.buccanet.android.ui.theme.Spacing
import chat.buccanet.android.ui.theme.commandLabel
import kotlinx.coroutines.launch
import uniffi.buccanet_ffi.Contact
import uniffi.buccanet_ffi.DeviceKind
import uniffi.buccanet_ffi.RoomInfo

/** The contacts a room can invite: not blocked, and not in the room already. */
fun invitable(contacts: List<Contact>, room: RoomInfo): List<Contact> {
    val inRoom = room.members.mapNotNull { it.personId }.toSet()
    return contacts.filter { !it.blocked && it.personId !in inRoom }
}

/** The contacts whose name holds [query], in any case; all of them for an empty query. */
fun matching(contacts: List<Contact>, query: String): List<Contact> =
    contacts.filter { query.isBlank() || it.name.contains(query.trim(), ignoreCase = true) }

/** The avatar of a contact on offer. */
private val PickAvatar = 40.dp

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
                EmptyPicker(
                    if (noContacts) R.string.members_add_people_no_contacts else R.string.members_add_people_all_in,
                )
                return@Column
            }
            OutlinedTextField(
                query, { query = it },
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
        EmptyPicker(R.string.members_add_people_no_match)
        return
    }
    LazyColumn(modifier) {
        items(shown, key = { it.personId }) { contact ->
            PickRow(contact, contact.personId in picker.picked, onToggle = { picker.onToggle(contact.personId) })
        }
    }
}

/** A contact to pick: the whole row toggles, and the checkbox shows the state. */
@Composable
private fun PickRow(contact: Contact, checked: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Checkbox, onValueChange = { onToggle() })
            .padding(horizontal = Spacing.L, vertical = Spacing.S).testTag("pick-contact"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.M),
    ) {
        Avatar(contact.face(), PickAvatar)
        Row(
            Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.S),
        ) {
            Text(contact.name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            if (contact.kind == DeviceKind.AGENT) AiLabel()
        }
        Checkbox(checked, onCheckedChange = null)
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
                .onSuccess { session.notify(invitedNotice(resources, chosen.map { it.name })); onDone() }
                .onFailure { session.fail(it); busy = false }
        }
    }
    ActionButton(
        onClick = { invite() },
        enabled = chosen.isNotEmpty(),
        busy = busy,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.L).testTag("invite-picked"),
    ) { Text(commandLabel(label)) }
}

@Composable
private fun EmptyPicker(@StringRes text: Int) {
    Text(
        stringResource(text),
        Modifier.fillMaxWidth().padding(Spacing.XL),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}
