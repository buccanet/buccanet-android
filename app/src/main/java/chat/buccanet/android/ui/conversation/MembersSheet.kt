package chat.buccanet.android.ui.conversation

import kotlinx.coroutines.CancellationException
import androidx.compose.material3.AlertDialog
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.ui.AiLabel
import chat.buccanet.android.ui.Avatar
import chat.buccanet.android.ui.JoinRequestRow
import chat.buccanet.android.ui.contacts.BlockDialog
import chat.buccanet.android.ui.contacts.blockPerson
import chat.buccanet.android.ui.contacts.unblockPerson
import chat.buccanet.android.ui.face
import chat.buccanet.android.ui.report.ReportSheet
import chat.buccanet.android.ui.report.reportTarget
import chat.buccanet.android.ui.theme.SectionTitle
import chat.buccanet.android.ui.theme.Spacing
import chat.buccanet.android.ui.theme.commandLabel
import kotlinx.coroutines.launch
import uniffi.buccanet_ffi.Activity
import uniffi.buccanet_ffi.DeviceKind
import uniffi.buccanet_ffi.MemberInfo
import uniffi.buccanet_ffi.Presence
import uniffi.buccanet_ffi.RoomInfo

/** The avatar of a member row. */
private val MemberAvatar = 40.dp

/** The spinner that stands in for a member's actions while one runs. */
private val ActionSpinner = 20.dp

/** Where the members sheet leads: closed, or to one member's profile, which a tap on the member's row opens. */
class MemberRoutes(val onDismiss: () -> Unit, val onMember: (String) -> Unit)

/**
 * The room's members with what each is doing, the people waiting to join, and a word on privacy.
 * The sheet opens fully and keeps its content above the navigation bar, so the last row clears the
 * gesture handle.
 */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MembersSheet(session: Session, room: RoomInfo, title: String, routes: MemberRoutes) {
    val onDismiss = routes.onDismiss
    val state by session.state.collectAsState()
    val pending = state.pending.filter { it.roomId == room.roomId }
    val seen = Seen(
        roomId = room.roomId,
        myDeviceId = state.myDeviceId,
        myPerson = room.members.firstOrNull { it.deviceId == state.myDeviceId }?.personId,
        activity = state.activity[room.roomId].orEmpty(),
        // A direct chat and a devices room have no members to remove.
        admin = room.admin && room.peer == null && !room.devices,
    )
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentWindowInsets = { SheetInsets },
    ) {
        LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(bottom = Spacing.XL)) {
            item {
                SheetTitle(title)
            }
            if (pending.isNotEmpty()) item { SectionTitle(stringResource(R.string.join_requests_waiting_header)) }
            items(pending, key = { it.requestId }) { request ->
                val padding = Modifier.padding(horizontal = Spacing.L, vertical = Spacing.S)
                val label = stringResource(R.string.join_requests_would_like_to_join, request.name)
                JoinRequestRow(session, request, label, padding)
            }
            item {
                val count = room.members.size
                SectionTitle(pluralStringResource(R.plurals.members_count, count, count))
            }
            items(room.members, key = { it.deviceId }) { member ->
                MemberRow(session, member, seen, routes)
            }
            if (!room.devices) item { RoomNotifications(session, room) }
            item { PrivacyNote() }
        }
    }
}

/** What the sheet knows about the person using this phone, whether it is an admin, and what each member is doing. */
private class Seen(
    val roomId: String,
    val myDeviceId: String,
    val myPerson: String?,
    val activity: List<Activity>,
    val admin: Boolean,
)

/** A member's line under the name: admin, and what the activity of its device says, an agent's step included. */
@Composable
private fun MemberInfo.status(activity: List<Activity>): String? {
    val now = activity.firstOrNull { it.deviceId == deviceId }
    val doing = when (now?.presence) {
        Presence.WORKING -> now.step ?: stringResource(R.string.members_status_working)
        Presence.ONLINE -> stringResource(R.string.members_status_online)
        Presence.AWAY -> stringResource(R.string.members_status_away)
        Presence.OFFLINE, null -> null
    }
    val role = if (admin) stringResource(R.string.members_status_admin) else null
    return listOfNotNull(role, doing).joinToString(" · ").ifEmpty { null }
}

@Composable
private fun MemberRow(session: Session, member: MemberInfo, seen: Seen, routes: MemberRoutes) {
    val own = member.deviceId == seen.myDeviceId
    val label = stringResource(R.string.members_open_profile, member.name)
    Row(
        Modifier.fillMaxWidth()
            .clickable(onClickLabel = label) { routes.onMember(member.deviceId) }
            .padding(start = Spacing.L, end = Spacing.XS, top = Spacing.S, bottom = Spacing.S)
            .testTag("member"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.M),
    ) {
        Avatar(member.face(), MemberAvatar)
        Column(Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.S),
            ) {
                val name = if (own) stringResource(R.string.members_name_you, member.name) else member.name
                Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                if (member.kind == DeviceKind.AGENT) AiLabel()
            }
            member.status(seen.activity)?.let {
                val muted = MaterialTheme.colorScheme.onSurfaceVariant
                Text(it, style = MaterialTheme.typography.bodyMedium, color = muted)
            }
        }
        MemberActions(session, member, seen, routes.onDismiss)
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
    val resources = LocalResources.current
    var busy by remember { mutableStateOf(false) }
    var reporting by remember { mutableStateOf(false) }
    val person = member.personId
    if (member.deviceId == seen.myDeviceId || (person != null && person == seen.myPerson)) return
    val run: (suspend () -> Unit) -> Unit = { action ->
        busy = true
        scope.launch {
            // A row that leaves the sheet cancels its action's coroutine, which is no failure to report.
            runCatching { action() }.onFailure { if (it !is CancellationException) session.fail(it) }
            busy = false
        }
    }
    val blocked = person != null && state.blocked.any { it.personId == person }
    if (busy) {
        CircularProgressIndicator(Modifier.padding(horizontal = Spacing.M).size(ActionSpinner), strokeWidth = 2.dp)
        return
    }
    if (person != null) {
        val contact = state.contacts.any { it.personId == person }
        PersonAction(session, member, PersonStanding(person, contact, blocked), run, onDismiss)
    }
    val block = person?.let { id ->
        BlockActions(
            blocked,
            onBlock = { run { session.blockPerson(id, member.name, resources) } },
            onUnblock = { run { session.unblockPerson(id, member.name, resources) } },
        )
    }
    val onSilence = { silenced: Boolean ->
        run { session.push.setMemberSilenced(seen.roomId, member.deviceId, silenced) }
    }
    val admin = session.adminActions(seen.roomId, member.takeIf { seen.admin })
    MemberMenu(member, MenuActions(block, onSilence, onReport = { reporting = true }, admin))
    if (reporting) ReportSheet(session, member.reportTarget(seen.roomId), onDismiss = { reporting = false })
}

/** Where a member's person stands with the person using this phone. */
private class PersonStanding(val personId: String, val contact: Boolean, val blocked: Boolean)

/** Blocked for a person blocked, Add contact for a stranger, and Message for a contact. */
@Composable
private fun PersonAction(
    session: Session,
    member: MemberInfo,
    standing: PersonStanding,
    run: (suspend () -> Unit) -> Unit,
    onDismiss: () -> Unit,
) {
    val resources = LocalResources.current
    val person = standing.personId
    when {
        standing.blocked -> Text(
            stringResource(R.string.members_blocked),
            Modifier.padding(horizontal = Spacing.M).testTag("member-blocked"),
            color = MaterialTheme.colorScheme.error,
        )

        !standing.contact -> TextButton(
            onClick = { run { session.people.addContact(person) } },
            modifier = Modifier.testTag("member-add-contact"),
        ) { Text(commandLabel(stringResource(R.string.members_add_contact))) }

        else -> TextButton(
            onClick = {
                run {
                    val room = session.people.openDirect(person)
                    val notice = resources.getString(R.string.members_direct_chat_ready, member.name)
                    if (room != null) session.notify(notice)
                    onDismiss()
                }
            },
            modifier = Modifier.testTag("member-message"),
        ) { Text(commandLabel(stringResource(R.string.common_message))) }
    }
}

@Composable
private fun PrivacyNote() {
    Text(
        stringResource(R.string.members_privacy_note),
        Modifier.padding(start = Spacing.L, end = Spacing.L, top = Spacing.L),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
