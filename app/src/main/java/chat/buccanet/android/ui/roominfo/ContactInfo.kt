package chat.buccanet.android.ui.roominfo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.ui.Avatar
import chat.buccanet.android.ui.conversation.RoomNotifications
import chat.buccanet.android.ui.face
import chat.buccanet.android.ui.lock.rememberUnlocker
import chat.buccanet.android.ui.lock.toggleLock
import chat.buccanet.android.ui.theme.SectionTitle
import chat.buccanet.android.ui.theme.Spacing
import kotlinx.coroutines.launch
import uniffi.buccanet_ffi.RoomInfo

/**
 * A direct chat's details, as the other person's contact info: their photo and name, their safety number with Mark
 * as verified, Report and Block, what the chat shared, its notifications, its lock, how long its new messages last,
 * and Delete chat. A direct chat has no member list, no admin marks and nobody to remove.
 */
@Composable
fun ContactInfo(session: Session, room: RoomInfo, title: String, routes: InfoRoutes) {
    var deleting by remember { mutableStateOf(false) }
    val other = room.members.firstOrNull { !it.own }
    LazyColumn(Modifier.fillMaxSize().testTag("contact-info")) {
        item(key = "top") { ContactTop(room, title, routes.onBack) }
        if (other != null) {
            item(key = "safety") {
                Column(Modifier.padding(Spacing.L), verticalArrangement = Arrangement.spacedBy(Spacing.M)) {
                    PersonActions(session, other, message = false, onDone = routes.onBack)
                    other.personId?.let { CommonRooms(session, it, onDone = routes.onBack) }
                    PersonSafety(session, room.roomId, other)
                }
            }
        }
        item(key = "shared") { SharedSection(session, room.roomId, direct = true, onMessage = routes.onMessage) }
        item(key = "notifications") { RoomNotifications(session, room) }
        item(key = "lock") { LockRow(session, room) }
        item(key = "disappearing") {
            Column(Modifier.fillMaxWidth().padding(bottom = Spacing.L)) {
                DisappearingChoicesList(room.disappearingSecs, enabled = room.admin) { edit ->
                    session.launch { session.gatherings.settings(room.roomId, edit) }
                }
            }
        }
        item(key = "delete") {
            TextButton(onClick = { deleting = true }, modifier = Modifier.padding(Spacing.L).testTag("chat-delete")) {
                Text(stringResource(R.string.chat_delete), color = MaterialTheme.colorScheme.error)
            }
        }
    }
    if (deleting) {
        DeleteChatDialog(title, onDismiss = { deleting = false }, onDelete = {
            deleting = false
            session.launch { session.gatherings.leave(room.roomId) }
        })
    }
}

/** The other person's face and name, with Back. */
@Composable
private fun ContactTop(room: RoomInfo, title: String, onBack: () -> Unit) {
    val other = room.members.firstOrNull { !it.own }
    Column(
        Modifier.fillMaxWidth().padding(Spacing.L),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.S),
    ) {
        Row(Modifier.fillMaxWidth()) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("room-info-back")) {
                Icon(painterResource(R.drawable.ic_back), stringResource(R.string.conversation_back))
            }
        }
        if (other != null) Avatar(other.face(), 96.dp)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.S)) {
            Text(title, style = MaterialTheme.typography.headlineSmall)
            if (other?.verified == true) VerifiedMark()
        }
    }
}

/** Lock this chat: it then opens only after the phone's own unlock. */
@Composable
private fun LockRow(session: Session, room: RoomInfo) {
    val unlocker = rememberUnlocker()
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxWidth()) {
        SectionTitle(stringResource(R.string.chat_lock_title))
        Row(
            Modifier.fillMaxWidth()
                .toggleable(room.locked, role = Role.Switch) { scope.launch { unlocker.toggleLock(session, room) } }
                .padding(horizontal = Spacing.L, vertical = Spacing.S).testTag("chat-lock"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.chat_lock), style = MaterialTheme.typography.bodyLarge)
                Text(
                    stringResource(R.string.chat_lock_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(room.locked, onCheckedChange = null)
        }
    }
}

/** Asks before a direct chat and its messages go from this phone. */
@Composable
private fun DeleteChatDialog(name: String, onDismiss: () -> Unit, onDelete: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.chat_delete_title, name)) },
        text = { Text(stringResource(R.string.chat_delete_body)) },
        confirmButton = {
            TextButton(onClick = onDelete, modifier = Modifier.testTag("chat-delete-confirm")) {
                Text(stringResource(R.string.chat_delete), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}
