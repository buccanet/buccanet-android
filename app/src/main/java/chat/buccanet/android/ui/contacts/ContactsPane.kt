package chat.buccanet.android.ui.contacts

import android.content.ClipData
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.ui.AiLabel
import chat.buccanet.android.ui.Avatar
import chat.buccanet.android.ui.face
import chat.buccanet.android.ui.report.ReportSheet
import chat.buccanet.android.ui.report.reportTarget
import chat.buccanet.android.ui.theme.ActionButton
import chat.buccanet.android.ui.theme.Buccanet
import chat.buccanet.android.ui.theme.SecondaryButton
import chat.buccanet.android.ui.theme.Spacing
import chat.buccanet.android.ui.theme.commandLabel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import uniffi.buccanet_ffi.Contact
import uniffi.buccanet_ffi.DeviceKind

/** The size of a person's avatar in the contact rows and on the card of a friend just added. */
internal val ContactAvatarSize = 44.dp

/** The person's contacts and the persons blocked, with Add a friend as the main action and the contact link to copy. */
@Composable
fun ContactsPane(session: Session, onOpen: (String) -> Unit, onAddFriend: () -> Unit) {
    val state by session.state.collectAsState()
    // Removing, blocking or unblocking outlives its row, which leaves its list as the lists change.
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize()) {
        ContactsActions(session, onAddFriend)
        if (state.contacts.isEmpty() && state.blocked.isEmpty()) {
            NoContacts()
            return@Column
        }
        LazyColumn {
            items(state.contacts, key = { it.personId }) { contact -> ContactRow(session, contact, scope, onOpen) }
            blockedItems(session, state.blocked, scope)
        }
    }
}

@Composable
private fun ContactsActions(session: Session, onAddFriend: () -> Unit) {
    val clipboard = LocalClipboard.current
    val copied = stringResource(R.string.contacts_link_copied)
    val scope = rememberCoroutineScope()
    Row(Modifier.fillMaxWidth().padding(Spacing.L), horizontalArrangement = Arrangement.spacedBy(Spacing.S)) {
        ActionButton(onClick = onAddFriend, modifier = Modifier.weight(1f).testTag("add-friend")) {
            if (!Buccanet.terminal) {
                Icon(
                    painterResource(R.drawable.ic_person_add),
                    null,
                    Modifier.padding(end = Spacing.S).size(ButtonDefaults.IconSize),
                )
            }
            Text(commandLabel(stringResource(R.string.contacts_add_friend)))
        }
        SecondaryButton(onClick = {
            scope.launch {
                runCatching { session.people.contactLink() }.onSuccess { link ->
                    clipboard.setClipEntry(ClipData.newPlainText("Buccanet contact link", link).toClipEntry())
                    session.notify(copied)
                }.onFailure { session.fail(it) }
            }
        }, modifier = Modifier.testTag("copy-contact-link")) {
            Text(commandLabel(stringResource(R.string.contacts_copy_link)))
        }
    }
}

@Composable
private fun NoContacts() {
    Box(Modifier.fillMaxSize().padding(Spacing.XXL), contentAlignment = Alignment.Center) {
        Text(
            stringResource(R.string.contacts_empty),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ContactRow(session: Session, contact: Contact, scope: CoroutineScope, onOpen: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .padding(start = Spacing.L, end = Spacing.XS, top = Spacing.S, bottom = Spacing.S)
            .testTag("contact"),
        horizontalArrangement = Arrangement.spacedBy(Spacing.M),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(contact.face(), ContactAvatarSize)
        Column(Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.S),
            ) {
                Text(contact.name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                if (contact.kind == DeviceKind.AGENT) AiLabel()
            }
            Text(
                pluralStringResource(R.plurals.contacts_devices, contact.devices.size, contact.devices.size),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(onClick = {
            scope.launch {
                runCatching { session.people.openDirect(contact.personId) }
                    .onSuccess { room -> room?.let { onOpen(it.roomId) } }
                    .onFailure { session.fail(it) }
            }
        }, modifier = Modifier.testTag("message-contact")) {
            Text(commandLabel(stringResource(R.string.common_message)))
        }
        ContactMenu(session, contact, scope)
    }
}

/** Remove, Report and Block, behind the row's more button; Block asks first. */
@Composable
private fun ContactMenu(session: Session, contact: Contact, scope: CoroutineScope) {
    val resources = LocalResources.current
    var open by remember { mutableStateOf(false) }
    var blocking by remember { mutableStateOf(false) }
    var reporting by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, modifier = Modifier.testTag("contact-more")) {
            Icon(painterResource(R.drawable.ic_more), stringResource(R.string.contacts_more, contact.name))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            ContactMenuItems(
                onRemove = {
                    open = false
                    scope.launch {
                        runCatching { session.people.removeContact(contact.personId) }.onFailure { session.fail(it) }
                    }
                },
                onReport = {
                    open = false
                    reporting = true
                },
                onBlock = {
                    open = false
                    blocking = true
                },
            )
        }
    }
    if (blocking) {
        BlockDialog(contact.name, onDismiss = { blocking = false }, onBlock = {
            blocking = false
            scope.launch { session.blockPerson(contact.personId, contact.name, resources) }
        })
    }
    if (reporting) ReportSheet(session, contact.reportTarget(), onDismiss = { reporting = false })
}

/** The entries of a contact's menu: Remove, Report and Block. */
@Composable
private fun ContactMenuItems(onRemove: () -> Unit, onReport: () -> Unit, onBlock: () -> Unit) {
    DropdownMenuItem(
        text = { Text(stringResource(R.string.common_remove)) },
        modifier = Modifier.testTag("contact-remove"),
        onClick = onRemove,
    )
    DropdownMenuItem(
        text = { Text(stringResource(R.string.contacts_report)) },
        modifier = Modifier.testTag("contact-report"),
        onClick = onReport,
    )
    DropdownMenuItem(
        text = { Text(stringResource(R.string.common_block)) },
        modifier = Modifier.testTag("contact-block"),
        onClick = onBlock,
    )
}
