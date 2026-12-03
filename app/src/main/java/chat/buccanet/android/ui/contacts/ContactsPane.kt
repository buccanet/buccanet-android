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
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import chat.buccanet.android.Session
import chat.buccanet.android.ui.AiLabel
import chat.buccanet.android.ui.Avatar
import chat.buccanet.android.ui.face
import chat.buccanet.android.ui.theme.ActionButton
import chat.buccanet.android.ui.theme.SecondaryButton
import kotlinx.coroutines.launch
import uniffi.buccanet_ffi.Contact
import uniffi.buccanet_ffi.DeviceKind

/** The person's contacts, its contact link, and adding someone from theirs. */
@Composable
fun ContactsPane(session: Session, onOpen: (String) -> Unit) {
    val state by session.state.collectAsState()
    var adding by remember { mutableStateOf(false) }
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionButton(onClick = {
                scope.launch {
                    runCatching { session.people.contactLink() }.onSuccess { link ->
                        clipboard.setClipEntry(ClipData.newPlainText("Buccanet contact link", link).toClipEntry())
                        session.notify("Contact link copied. Whoever opens it can add you and message you.")
                    }.onFailure { session.fail(it) }
                }
            }, modifier = Modifier.weight(1f).testTag("copy-contact-link")) {
                Text("Copy my contact link")
            }
            SecondaryButton(onClick = { adding = true }, modifier = Modifier.testTag("add-contact-link")) { Text("Add from a link") }
        }
        if (state.contacts.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    "No contact yet. Add someone from a room's member list, or from their contact link.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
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
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp).testTag("contact"),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(contact.face(), 44.dp)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(contact.name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                if (contact.kind == DeviceKind.AGENT) AiLabel()
            }
            Text(
                if (devices == 1) "1 device" else "$devices devices",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(onClick = {
            scope.launch {
                runCatching { session.people.openDirect(contact.personId) }
                    .onSuccess { room -> room?.let { onOpen(it.roomId) } }
                    .onFailure { session.fail(it) }
            }
        }, modifier = Modifier.testTag("message-contact")) { Text("Message") }
        TextButton(onClick = {
            scope.launch { runCatching { session.people.removeContact(contact.personId) }.onFailure { session.fail(it) } }
        }) { Text("Remove") }
    }
}
