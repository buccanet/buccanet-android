package chat.buccanet.android.ui.roominfo

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.ui.displayName
import chat.buccanet.android.ui.theme.Spacing
import uniffi.buccanet_ffi.MemberInfo
import uniffi.buccanet_ffi.RoomInfo

/**
 * What a person's profile offers about them: Message, which opens the direct chat, unless [message] is off as in
 * that chat's own contact info, then Add contact for a stranger, or In your contacts with Remove contact. A member
 * whose person card has not arrived offers neither.
 */
@Composable
fun PersonActions(session: Session, member: MemberInfo, message: Boolean, onDone: () -> Unit) {
    val state by session.state.collectAsState()
    val person = member.personId ?: return
    if (state.blocked.any { it.personId == person }) return
    val contact = state.contacts.any { it.personId == person }
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.S), verticalAlignment = Alignment.CenterVertically) {
        if (message) {
            FilledTonalButton(
                onClick = {
                    onDone()
                    session.launch { session.people.openDirect(person)?.let { session.show(it.roomId) } }
                },
                modifier = Modifier.testTag("profile-message"),
            ) { Text(stringResource(R.string.common_message)) }
        }
        if (!contact) {
            OutlinedButton(
                onClick = { session.launch { session.people.addContact(person) } },
                modifier = Modifier.testTag("profile-add-contact"),
            ) { Text(stringResource(R.string.members_add_contact)) }
        }
    }
    if (contact) ContactStanding(session, person)
}

/** In your contacts, and Remove contact, which keeps the rooms you share. */
@Composable
private fun ContactStanding(session: Session, person: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.S)) {
        Text(
            stringResource(R.string.profile_in_contacts),
            Modifier.weight(1f).testTag("profile-in-contacts"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(
            onClick = { session.launch { session.people.removeContact(person) } },
            modifier = Modifier.testTag("profile-remove-contact"),
        ) { Text(stringResource(R.string.profile_remove_contact)) }
    }
}

/** The rooms this phone shares with [person] besides direct chats, each opening its room. */
@Composable
fun CommonRooms(session: Session, person: String, onDone: () -> Unit) {
    val state by session.state.collectAsState()
    val common = state.rooms.filter { it.shares(person) }
    if (common.isEmpty()) return
    Column(Modifier.fillMaxWidth()) {
        Text(
            pluralStringResource(R.plurals.profile_common_rooms, common.size, common.size),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        common.forEach { room ->
            val name = room.displayName() ?: stringResource(R.string.rooms_untitled)
            Text(
                name,
                Modifier.fillMaxWidth().heightIn(min = Spacing.TouchTarget)
                    .clickable {
                        onDone()
                        session.show(room.roomId)
                    }.padding(vertical = Spacing.M).testTag("profile-common-room"),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}

/** True for a group of this phone that [person] is a member of. */
private fun RoomInfo.shares(person: String): Boolean =
    peer == null && !devices && members.any { !it.own && it.personId == person }
