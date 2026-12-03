package chat.buccanet.android.ui

import android.content.ClipData
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import chat.buccanet.android.Session
import kotlinx.coroutines.launch
import uniffi.buccanet_ffi.MemberInfo
import uniffi.buccanet_ffi.RoomInfo
import uniffi.buccanet_ffi.inviteMessage

@Composable
fun NewRoomDialog(session: Session, onDismiss: () -> Unit, onCreated: (String) -> Unit) {
    var title by remember { mutableStateOf("") }
    var approval by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("New room") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    title, { title = it }, label = { Text("Name") }, singleLine = true,
                    modifier = Modifier.testTag("room-title"),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Approve each join", Modifier.weight(1f))
                    Switch(approval, { approval = it })
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            BusyButton(busy, onClick = {
                busy = true
                scope.launch {
                    runCatching { session.createRoom(title, approval, 32u) }
                        .onSuccess { room -> room?.let { onCreated(it.roomId) } }
                        .onFailure { error = it.message; busy = false }
                }
            }, modifier = Modifier.testTag("create-room")) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun JoinDialog(session: Session, initial: String, onDismiss: () -> Unit) {
    var link by remember { mutableStateOf(initial) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Join a room") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    link, { link = it }, label = { Text("Invite link") }, singleLine = true,
                    modifier = Modifier.testTag("invite-link"),
                )
                Text(
                    "An admin of the room lets you in. The room appears as soon as they do.",
                    style = MaterialTheme.typography.bodySmall,
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            BusyButton(busy, onClick = {
                busy = true
                // The whole link goes to the core: its `#` fragment holds the admins' request keys.
                scope.launch {
                    runCatching { session.join(link.trim()) }.onSuccess { onDismiss() }.onFailure { error = it.message; busy = false }
                }
            }, enabled = link.isNotBlank(), modifier = Modifier.testTag("ask-join")) { Text("Ask to join") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Shows a room's invite link. Its `#` fragment holds the admins' request keys, so it travels whole. */
@Composable
fun InviteDialog(link: String, onDismiss: () -> Unit) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Invite to this room") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Send this link to a person. Copy invite also copies the command an AI agent runs to join.")
                Text(link, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(onClick = {
                val message = inviteMessage(link)
                scope.launch {
                    clipboard.setClipEntry(ClipData.newPlainText("Buccanet invite", message).toClipEntry())
                    onDismiss()
                }
            }) { Text("Copy invite") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MembersSheet(session: Session, room: RoomInfo, onDismiss: () -> Unit) {
    val state by session.state.collectAsState()
    val pending = state.pending.filter { it.roomId == room.roomId }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(pending, key = { it.requestId }) { request -> JoinRequestRow(session, request, "${request.name} asks to join") }
            item { Text("${room.members.size} members", style = MaterialTheme.typography.titleSmall) }
            items(room.members, key = { it.deviceId }) { member ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Avatar(member.name, member.kind, 28.dp)
                    Text(member.name + if (member.deviceId == state.myDeviceId) " (you)" else "", Modifier.weight(1f))
                    if (member.admin) Text("admin", style = MaterialTheme.typography.labelSmall)
                    MemberActions(session, member, own = room.members.firstOrNull { it.deviceId == state.myDeviceId }?.personId, onDismiss)
                }
            }
            item {
                Text(
                    "Messages and names are end to end encrypted with MLS. " +
                        "The relay stores sealed messages for 30 days and knows no member list.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

/** Add contact, or Message once the member's person is a contact; nothing for this person's own devices. */
@Composable
private fun MemberActions(session: Session, member: MemberInfo, own: String?, onDismiss: () -> Unit) {
    val state by session.state.collectAsState()
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    val person = member.personId ?: return
    if (person == own) return
    fun run(action: suspend () -> Unit) {
        busy = true
        scope.launch {
            runCatching { action() }.onFailure { session.notify(it.message.orEmpty()) }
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

/** A dialog's confirm button that turns into a spinner while its action waits for the relay. */
@Composable
private fun BusyButton(
    busy: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    Button(onClick = onClick, enabled = enabled && !busy, modifier = modifier) {
        if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else content()
    }
}
