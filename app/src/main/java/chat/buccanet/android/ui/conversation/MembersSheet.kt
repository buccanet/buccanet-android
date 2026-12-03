package chat.buccanet.android.ui.conversation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import chat.buccanet.android.Session
import chat.buccanet.android.ui.AiLabel
import chat.buccanet.android.ui.Avatar
import chat.buccanet.android.ui.face
import chat.buccanet.android.ui.JoinRequestRow
import chat.buccanet.android.ui.theme.SectionTitle
import kotlinx.coroutines.launch
import uniffi.buccanet_ffi.Activity
import uniffi.buccanet_ffi.DeviceKind
import uniffi.buccanet_ffi.MemberInfo
import uniffi.buccanet_ffi.Presence
import uniffi.buccanet_ffi.RoomInfo

/**
 * The room's members with what each is doing, the people waiting to join, and a word on privacy.
 * The sheet opens fully and keeps its content above the navigation bar, so the last row clears the
 * gesture handle.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MembersSheet(session: Session, room: RoomInfo, title: String, onDismiss: () -> Unit) {
    val state by session.state.collectAsState()
    val pending = state.pending.filter { it.roomId == room.roomId }
    val seen = Seen(
        myDeviceId = state.myDeviceId,
        myPerson = room.members.firstOrNull { it.deviceId == state.myDeviceId }?.personId,
        activity = state.activity[room.roomId].orEmpty(),
    )
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentWindowInsets = { WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom) },
    ) {
        LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                Text(title, Modifier.padding(horizontal = 16.dp).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            }
            if (pending.isNotEmpty()) item { SectionTitle("Waiting to join") }
            items(pending, key = { it.requestId }) { request ->
                JoinRequestRow(session, request, "${request.name} would like to join", Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            }
            item { SectionTitle(if (room.members.size == 1) "1 member" else "${room.members.size} members") }
            items(room.members, key = { it.deviceId }) { member ->
                MemberRow(session, member, seen, onDismiss)
            }
            item { PrivacyNote() }
        }
    }
}

/** What the sheet knows about the person using this phone and what each member is doing. */
private class Seen(val myDeviceId: String, val myPerson: String?, val activity: List<Activity>)

/** A member's line under the name: admin, and what the activity of its device says. */
private fun MemberInfo.status(activity: List<Activity>): String? {
    val presence = activity.firstOrNull { it.deviceId == deviceId }?.presence
    val doing = when (presence) {
        Presence.WORKING -> "Working on it"
        Presence.ONLINE -> "Online"
        Presence.AWAY -> "Away"
        Presence.OFFLINE, null -> null
    }
    return listOfNotNull(if (admin) "Admin" else null, doing).joinToString(" · ").ifEmpty { null }
}

@Composable
private fun MemberRow(session: Session, member: MemberInfo, seen: Seen, onDismiss: () -> Unit) {
    val own = member.deviceId == seen.myDeviceId
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Avatar(member.face(), 40.dp)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(member.name + if (own) " (you)" else "", style = MaterialTheme.typography.titleMedium, maxLines = 1)
                if (member.kind == DeviceKind.AGENT) AiLabel()
            }
            member.status(seen.activity)?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        MemberActions(session, member, seen.myPerson, onDismiss)
    }
}

/** Add contact, or Message once the member's person is a contact; nothing for this person's own devices. */
@Composable
private fun MemberActions(session: Session, member: MemberInfo, myPerson: String?, onDismiss: () -> Unit) {
    val state by session.state.collectAsState()
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    val person = member.personId ?: return
    if (person == myPerson) return
    fun run(action: suspend () -> Unit) {
        busy = true
        scope.launch {
            runCatching { action() }.onFailure { session.fail(it) }
            busy = false
        }
    }
    when {
        busy -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        state.contacts.none { it.personId == person } ->
            TextButton(onClick = { run { session.people.addContact(person) } }, modifier = Modifier.testTag("member-add-contact")) {
                Text("Add contact")
            }
        else -> TextButton(onClick = {
            run {
                session.people.openDirect(person)?.let { session.notify("Direct chat with ${member.name} is in your chats.") }
                onDismiss()
            }
        }, modifier = Modifier.testTag("member-message")) { Text("Message") }
    }
}

@Composable
private fun PrivacyNote() {
    Text(
        "Messages and names are end to end encrypted with MLS. The relay keeps sealed messages for 30 days and holds no member list.",
        Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
