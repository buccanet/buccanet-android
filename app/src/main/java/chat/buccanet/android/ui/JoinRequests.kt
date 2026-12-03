package chat.buccanet.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import chat.buccanet.android.Session
import chat.buccanet.android.SessionState
import kotlinx.coroutines.launch
import uniffi.buccanet_ffi.PendingJoin

/** The people waiting to join the rooms this device administers, above the room list. */
fun LazyListScope.joinRequestItems(session: Session, state: SessionState) {
    val joins = state.pending.filter { it.code == null }
    if (joins.isEmpty()) return
    item(key = "waiting-header") {
        Text(
            "Waiting to join", Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp),
            style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
        )
    }
    items(joins, key = { it.requestId }) { request ->
        val room = state.rooms.firstOrNull { it.roomId == request.roomId }?.displayName(state.contacts) ?: "your room"
        JoinRequestRow(session, request, "${request.name} asks to join $room", Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
    }
}

/**
 * Someone waiting to join a room, with the admin's two answers. The buttons wait for the relay,
 * so they turn into a spinner until it answers.
 */
@Composable
fun JoinRequestRow(session: Session, request: PendingJoin, label: String, modifier: Modifier = Modifier) {
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    fun decide(approve: Boolean) {
        busy = true
        scope.launch {
            runCatching { session.decide(request, approve) }.onFailure { error = it.message }
            busy = false
        }
    }
    Column(modifier.fillMaxWidth().testTag("join-request")) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Avatar(request.name, request.kind, 28.dp)
            Text(label, Modifier.weight(1f))
            if (busy) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
                Button(onClick = { decide(true) }, modifier = Modifier.testTag("let-in")) { Text("Let in") }
                OutlinedButton(onClick = { decide(false) }) { Text("Decline") }
            }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    }
}
