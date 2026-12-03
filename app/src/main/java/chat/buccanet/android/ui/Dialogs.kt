package chat.buccanet.android.ui

import android.content.ClipData
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import chat.buccanet.android.Session
import chat.buccanet.android.failureText
import chat.buccanet.android.ui.theme.ActionButton
import chat.buccanet.android.ui.theme.JetBrainsMono
import kotlinx.coroutines.launch
import uniffi.buccanet_ffi.inviteMessage

/** Creates a room; Approve each join keeps every newcomer waiting for an admin. */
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
                ApprovalSwitch(approval, onChange = { approval = it })
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            ActionButton(onClick = {
                busy = true
                scope.launch {
                    runCatching { session.createRoom(title, approval, 32u) }
                        .onSuccess { room -> room?.let { onCreated(it.roomId) } }
                        .onFailure { error = failureText(it); busy = false }
                }
            }, busy = busy, modifier = Modifier.testTag("create-room")) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** The whole row toggles, so the target is the row and the switch only shows the state. */
@Composable
private fun ApprovalSwitch(approval: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(approval, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Approve each join", style = MaterialTheme.typography.bodyLarge)
            Text(
                "You let in each person or agent who opens the invite link.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(approval, onCheckedChange = null)
    }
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
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            ActionButton(onClick = {
                busy = true
                // The whole link goes to the core: its `#` fragment holds the admins' request keys.
                scope.launch {
                    runCatching { session.join(link.trim()) }.onSuccess { onDismiss() }.onFailure { error = failureText(it); busy = false }
                }
            }, enabled = link.isNotBlank(), busy = busy, modifier = Modifier.testTag("ask-join")) { Text("Ask to join") }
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
                Text(link, fontFamily = JetBrainsMono, style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("invite-link-text"))
            }
        },
        confirmButton = {
            ActionButton(onClick = {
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
