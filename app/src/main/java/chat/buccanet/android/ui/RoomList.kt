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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import chat.buccanet.android.Session
import uniffi.buccanet_ffi.DeviceKind

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomList(session: Session, onOpen: (String) -> Unit) {
    val state by session.state.collectAsState()
    var creating by remember { mutableStateOf(false) }
    var joining by remember { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Buccanet") },
                actions = {
                    TextButton(onClick = { joining = true }, modifier = Modifier.testTag("join")) { Text("Join") }
                    TextButton(onClick = { creating = true }, modifier = Modifier.testTag("new-room")) { Text("New room") }
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            state.notice?.let { Text(it, Modifier.fillMaxWidth().clickable { session.dismissNotice() }.padding(12.dp), color = MaterialTheme.colorScheme.primary) }
            if (state.rooms.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("No room yet. Create one, or join with an invite link.") }
            }
            LazyColumn {
                items(state.rooms, key = { it.roomId }) { room ->
                    val last = state.messages[room.roomId]?.lastOrNull()
                    val agents = room.members.count { it.kind == DeviceKind.AGENT }
                    Row(
                        Modifier.fillMaxWidth().testTag("room").clickable { onOpen(room.roomId) }.padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Avatar(room.displayName() ?: "Room", DeviceKind.HUMAN, 42.dp)
                        Column(Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(room.displayName() ?: "Untitled room", style = MaterialTheme.typography.titleMedium, maxLines = 1)
                                if (agents > 0) Text("$agents ai", color = AgentBlue, fontFamily = FontFamily.Monospace)
                            }
                            Text(
                                last?.let { "${if (it.own) "You" else it.authorName}: ${it.text}" } ?: "${room.members.size} members",
                                maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
    if (creating) NewRoomDialog(session, onDismiss = { creating = false }, onCreated = { creating = false; onOpen(it) })
    if (joining) JoinDialog(session, onDismiss = { joining = false })
}
