package chat.buccanet.android.ui

import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import chat.buccanet.android.Session
import chat.buccanet.android.SessionState
import chat.buccanet.android.ui.invitations.invitationItems
import uniffi.buccanet_ffi.DeviceKind
import uniffi.buccanet_ffi.RoomInfo

/** The rooms of this device, below the invitations waiting for an answer. */
@Composable
fun RoomsPane(session: Session, onOpen: (String) -> Unit, onDevices: () -> Unit) {
    val state by session.state.collectAsState()
    val waitingDevices = state.pending.filter { it.code != null }
    if (state.rooms.isEmpty() && state.invitations.isEmpty() && state.pending.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("No room yet. Create one, or join with an invite link.") }
        return
    }
    LazyColumn {
        items(waitingDevices, key = { it.requestId }) { request ->
            Text(
                "${request.name} asks to be one of your devices. Open Devices to compare its code.",
                Modifier.fillMaxWidth().clickable(onClick = onDevices).padding(16.dp).testTag("device-waiting"),
                color = MaterialTheme.colorScheme.primary,
            )
        }
        joinRequestItems(session, state)
        invitationItems(session, state.invitations)
        items(state.rooms, key = { it.roomId }) { room -> RoomRow(state, room, onOpen) }
    }
}

@Composable
private fun RoomRow(state: SessionState, room: RoomInfo, onOpen: (String) -> Unit) {
    val last = state.messages[room.roomId]?.lastOrNull()
    val agents = room.members.count { it.kind == DeviceKind.AGENT }
    val name = room.displayName(state.contacts)
    Row(
        Modifier.fillMaxWidth().testTag("room").clickable { onOpen(room.roomId) }.padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(name ?: "Room", DeviceKind.HUMAN, 42.dp)
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(name ?: "Untitled room", style = MaterialTheme.typography.titleMedium, maxLines = 1)
                if (agents > 0) Text("$agents ai", color = AgentBlue, fontFamily = FontFamily.Monospace)
            }
            Text(
                last?.let { "${if (it.own) "You" else it.authorName}: ${it.text}" } ?: "${room.members.size} members",
                maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
