package chat.buccanet.android.ui.contacts

import android.content.ClipData
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import chat.buccanet.android.Session
import chat.buccanet.android.ui.Avatar
import kotlinx.coroutines.launch
import uniffi.buccanet_ffi.Contact

/** The person's contacts, its contact link, and adding someone from theirs. */
@Composable
fun ContactsPane(session: Session, onOpen: (String) -> Unit) {
    val state by session.state.collectAsState()
    var adding by remember { mutableStateOf(false) }
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                scope.launch {
                    runCatching { session.people.contactLink() }.onSuccess { link ->
                        clipboard.setClipEntry(ClipData.newPlainText("Buccanet contact link", link).toClipEntry())
                        session.notify("Contact link copied. Whoever opens it can add you and message you.")
                    }.onFailure { session.notify(it.message.orEmpty()) }
                }
            }, enabled = state.live, modifier = Modifier.weight(1f).testTag("copy-contact-link")) {
                // The link names this person's mailbox, which exists once the device is connected.
                Text(if (state.live) "Copy my contact link" else "Connecting…")
            }
            OutlinedButton(onClick = { adding = true }, modifier = Modifier.testTag("add-contact-link")) { Text("Add from a link") }
        }
        if (state.contacts.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text("No contact yet. Add someone from a room's member list, or from their contact link.")
            }
            return@Column
        }
        LazyColumn {
            items(state.contacts, key = { it.personId }) { contact -> ContactRow(session, contact, onOpen) }
        }
    }
    if (adding) AddContactDialog(session, "", onDismiss = { adding = false })
}

@Composable
private fun ContactRow(session: Session, contact: Contact, onOpen: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    val devices = contact.devices.size
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).testTag("contact"),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(contact.name, contact.kind, 36.dp)
        Column(Modifier.weight(1f)) {
            Text(contact.name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            Text(
                if (devices == 1) "1 device" else "$devices devices",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(onClick = {
            scope.launch {
                runCatching { session.people.openDirect(contact.personId) }
                    .onSuccess { room -> room?.let { onOpen(it.roomId) } }
                    .onFailure { session.notify(it.message.orEmpty()) }
            }
        }, modifier = Modifier.testTag("message-contact")) { Text("Message") }
        TextButton(onClick = {
            scope.launch { runCatching { session.people.removeContact(contact.personId) }.onFailure { session.notify(it.message.orEmpty()) } }
        }) { Text("Remove") }
    }
}
