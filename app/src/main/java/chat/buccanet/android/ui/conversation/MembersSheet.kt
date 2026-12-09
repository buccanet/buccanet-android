package chat.buccanet.android.ui.conversation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.ui.AiLabel
import chat.buccanet.android.ui.Avatar
import chat.buccanet.android.ui.face
import chat.buccanet.android.ui.JoinRequestRow
import chat.buccanet.android.ui.contacts.BlockDialog
import chat.buccanet.android.ui.report.ReportSheet
import chat.buccanet.android.ui.report.reportTarget
import chat.buccanet.android.ui.contacts.blockPerson
import chat.buccanet.android.ui.contacts.unblockPerson
import chat.buccanet.android.ui.theme.SectionTitle
import chat.buccanet.android.ui.theme.commandLabel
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
        roomId = room.roomId,
        myDeviceId = state.myDeviceId,
        myPerson = room.members.firstOrNull { it.deviceId == state.myDeviceId }?.personId,
        activity = state.activity[room.roomId].orEmpty(),
    )
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentWindowInsets = { SheetInsets },
    ) {
        LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                SheetTitle(title)
            }
            if (pending.isNotEmpty()) item { SectionTitle("Waiting to join") }
            items(pending, key = { it.requestId }) { request ->
                val padding = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                JoinRequestRow(session, request, "${request.name} would like to join", padding)
            }
            item { SectionTitle(if (room.members.size == 1) "1 member" else "${room.members.size} members") }
            items(room.members, key = { it.deviceId }) { member ->
                MemberRow(session, member, seen, onDismiss)
            }
            if (!room.devices) item { RoomNotifications(session, room) }
            item { PrivacyNote() }
        }
    }
}

/** What the sheet knows about the person using this phone and what each member is doing. */
private class Seen(val roomId: String, val myDeviceId: String, val myPerson: String?, val activity: List<Activity>)

/** A member's line under the name: admin, and what the activity of its device says, an agent's step included. */
private fun MemberInfo.status(activity: List<Activity>): String? {
    val now = activity.firstOrNull { it.deviceId == deviceId }
    val doing = when (now?.presence) {
        Presence.WORKING -> now.step ?: "Working on it"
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
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp).testTag("member"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Avatar(member.face(), 40.dp)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val name = member.name + if (own) " (you)" else ""
                Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                if (member.kind == DeviceKind.AGENT) AiLabel()
            }
            member.status(seen.activity)?.let {
                val muted = MaterialTheme.colorScheme.onSurfaceVariant
                Text(it, style = MaterialTheme.typography.bodyMedium, color = muted)
            }
        }
        MemberActions(session, member, seen, onDismiss)
    }
}

/**
 * Add contact, or Message once the member's person is a contact, then Report, Silence and Block behind the more
 * button; Blocked, with Unblock behind the button, for a person blocked. A member with no person card gets the
 * menu alone, and this person's own devices get nothing.
 */
@Composable
private fun MemberActions(session: Session, member: MemberInfo, seen: Seen, onDismiss: () -> Unit) {
    val state by session.state.collectAsState()
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var reporting by remember { mutableStateOf(false) }
    val person = member.personId
    if (member.deviceId == seen.myDeviceId || (person != null && person == seen.myPerson)) return
    val contact = person?.let { id -> state.contacts.firstOrNull { it.personId == id } }
    val blocked = person != null && state.blocked.any { it.personId == person }
    fun run(action: suspend () -> Unit) {
        busy = true
        scope.launch {
            runCatching { action() }.onFailure { session.fail(it) }
            busy = false
        }
    }
    when {
        busy -> CircularProgressIndicator(Modifier.padding(horizontal = 14.dp).size(20.dp), strokeWidth = 2.dp)
        person == null -> Unit
        blocked -> Text("Blocked", Modifier.padding(horizontal = 12.dp).testTag("member-blocked"), color = MaterialTheme.colorScheme.error)
        contact == null -> TextButton(onClick = { run { session.people.addContact(person) } }, modifier = Modifier.testTag("member-add-contact")) {
            Text(commandLabel("Add contact"))
        }
        else -> TextButton(onClick = {
            run {
                val room = session.people.openDirect(person)
                if (room != null) session.notify("Direct chat with ${member.name} is in your chats.")
                onDismiss()
            }
        }, modifier = Modifier.testTag("member-message")) { Text(commandLabel("Message")) }
    }
    if (busy) return
    val block = person?.let { id ->
        BlockActions(blocked, onBlock = { run { session.blockPerson(id, member.name) } }, onUnblock = { run { session.unblockPerson(id, member.name) } })
    }
    val onSilence = { silenced: Boolean -> run { session.push.setMemberSilenced(seen.roomId, member.deviceId, silenced) } }
    MemberMenu(member, MenuActions(block, onSilence, onReport = { reporting = true }))
    if (reporting) ReportSheet(session, member.reportTarget(seen.roomId), onDismiss = { reporting = false })
}

/** Whether a member's person is blocked, and how to change it. */
private class BlockActions(val blocked: Boolean, val onBlock: () -> Unit, val onUnblock: () -> Unit)

/** What a member's more button offers: blocking when its person is known, silencing, and reporting. */
private class MenuActions(val block: BlockActions?, val onSilence: (Boolean) -> Unit, val onReport: () -> Unit)

/**
 * Report, Silence notifications or Hear notifications, and Block behind a member's more button, Block confirmed by
 * the dialog that says what blocking does, or Unblock for a person blocked.
 */
@Composable
private fun MemberMenu(member: MemberInfo, actions: MenuActions) {
    var open by remember { mutableStateOf(false) }
    var blocking by remember { mutableStateOf(false) }
    val close = { action: () -> Unit -> { open = false; action() } }
    Box {
        IconButton(onClick = { open = true }, modifier = Modifier.testTag("member-more")) {
            Icon(painterResource(R.drawable.ic_more), "More for ${member.name}")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            MenuItem("Report…", "member-report", close(actions.onReport))
            if (member.silenced) {
                MenuItem("Hear notifications", "member-unsilence", close { actions.onSilence(false) })
            } else {
                MenuItem("Silence notifications", "member-silence", close { actions.onSilence(true) })
            }
            actions.block?.let { block ->
                if (block.blocked) MenuItem("Unblock", "member-unblock", close(block.onUnblock))
                else MenuItem("Block", "member-block", close { blocking = true })
            }
        }
    }
    val block = actions.block
    if (blocking && block != null) {
        BlockDialog(member.name, onDismiss = { blocking = false }, onBlock = {
            blocking = false
            block.onBlock()
        })
    }
}

@Composable
private fun MenuItem(label: String, tag: String, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(label) }, modifier = Modifier.testTag(tag), onClick = onClick)
}

@Composable
private fun PrivacyNote() {
    Text(
        "Messages and names are end to end encrypted with MLS. " +
            "The relay keeps sealed messages for 30 days and holds no member list.",
        Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
