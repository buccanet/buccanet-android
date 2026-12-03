package chat.buccanet.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.SessionState
import chat.buccanet.android.ui.invitations.invitationItems
import chat.buccanet.android.ui.theme.Buccanet
import chat.buccanet.android.ui.theme.SectionTitle
import java.time.LocalDate
import java.time.ZoneId
import uniffi.buccanet_ffi.DeviceKind
import uniffi.buccanet_ffi.PendingJoin
import uniffi.buccanet_ffi.RoomInfo

/** The rooms of this device, below the devices, the people waiting to join and the invitations that need an answer. */
@Composable
fun RoomsPane(session: Session, onOpen: (String) -> Unit, onDevices: () -> Unit) {
    val state by session.state.collectAsState()
    val waitingDevices = state.pending.filter { it.code != null }
    val joins = state.joinCards()
    if (state.rooms.isEmpty() && state.invitations.isEmpty() && waitingDevices.isEmpty() && joins.isEmpty()) {
        NoRooms()
        return
    }
    val sections = waitingDevices.isNotEmpty() || state.invitations.isNotEmpty() || joins.isNotEmpty()
    LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
        items(waitingDevices, key = { it.requestId }) { request -> WaitingDeviceRow(request, onDevices) }
        joinRequestItems(session, state)
        if (state.invitations.isNotEmpty()) item(key = "invitations-header") { SectionTitle("Invitations") }
        invitationItems(session, state.invitations)
        if (sections && state.rooms.isNotEmpty()) item(key = "chats-header") { SectionTitle("Chats") }
        items(state.rooms, key = { it.roomId }) { room -> RoomRow(state, room, onOpen) }
    }
}

@Composable
private fun NoRooms() {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("No chats yet", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(
            "Create a room with New room, or join one with an invite link.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun WaitingDeviceRow(request: PendingJoin, onDevices: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onDevices).padding(horizontal = 16.dp, vertical = 14.dp).testTag("device-waiting"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(painterResource(R.drawable.ic_devices), null, tint = MaterialTheme.colorScheme.primary)
        Text(
            "${request.name} asks to be one of your devices. Open Devices to compare its code.",
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

/** Who a room row shows: the other person of a direct chat, or the room itself by its name. */
private fun RoomInfo.face(name: String): Face {
    val other = peer?.let { person -> members.firstOrNull { it.personId == person } }
    return other?.face() ?: Face(name, DeviceKind.HUMAN, roomId)
}

/** The last line of a row: who wrote the newest message and its text, or the members before any. */
private fun lastLine(state: SessionState, room: RoomInfo): String {
    val last = state.messages[room.roomId]?.lastOrNull() ?: return if (room.members.size == 1) "1 member" else "${room.members.size} members"
    return when {
        last.own -> "You: ${last.text}"
        room.peer != null -> last.text
        else -> "${last.authorName}: ${last.text}"
    }
}

@Composable
private fun RoomRow(state: SessionState, room: RoomInfo, onOpen: (String) -> Unit) {
    val name = room.displayName(state.contacts) ?: "Untitled room"
    val unread = room.unread.toInt()
    Row(
        Modifier.fillMaxWidth().testTag("room").clickable { onOpen(room.roomId) }.padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(room.face(name), 52.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(name, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (room.members.any { it.kind == DeviceKind.AGENT }) AiLabel()
                }
                state.messages[room.roomId]?.lastOrNull()?.let { RowTime(it.at, highlighted = unread > 0) }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    lastLine(state, room),
                    Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (unread > 0) UnreadBadge(unread)
            }
        }
    }
}

/** When the newest message arrived, in the preset's green while the room has unread messages. */
@Composable
private fun RowTime(at: String, highlighted: Boolean) {
    val zone = remember { ZoneId.systemDefault() }
    val colors = MaterialTheme.colorScheme
    Text(
        listTime(at, zone, LocalDate.now(zone), twentyFour = Buccanet.terminal),
        style = MaterialTheme.typography.labelMedium,
        color = if (highlighted) colors.primary else colors.onSurfaceVariant,
    )
}

/** The count of messages from others since the person last read the room. */
@Composable
private fun UnreadBadge(count: Int) {
    val accents = Buccanet.accents
    val label = if (count > 99) "99+" else "$count"
    if (Buccanet.terminal) {
        Text("[$label]", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        return
    }
    Text(
        label,
        Modifier.background(accents.action, CircleShape).defaultMinSize(minWidth = 22.dp).padding(horizontal = 7.dp, vertical = 2.dp),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = accents.onAction,
        textAlign = TextAlign.Center,
    )
}
