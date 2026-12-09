package chat.buccanet.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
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
import chat.buccanet.android.failureText
import chat.buccanet.android.SessionState
import chat.buccanet.android.ui.theme.ActionButton
import chat.buccanet.android.ui.theme.Buccanet
import chat.buccanet.android.ui.theme.SecondaryButton
import chat.buccanet.android.ui.theme.SectionTitle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import uniffi.buccanet_ffi.PendingJoin

/**
 * The admin's answer to someone waiting to join. The relay takes a moment, so the answer shows as
 * busy until it replies, and a failure stays next to the request.
 */
@Stable
class JoinDecision(private val session: Session, private val request: PendingJoin, private val scope: CoroutineScope) {
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    fun decide(approve: Boolean) {
        busy = true
        scope.launch {
            runCatching { session.decide(request, approve) }.onFailure { error = failureText(it) }
            busy = false
        }
    }
}

@Composable
fun rememberJoinDecision(session: Session, request: PendingJoin): JoinDecision {
    val scope = rememberCoroutineScope()
    return remember(request.requestId) { JoinDecision(session, request, scope) }
}

/** Who else can answer a join request: any admin of the room. */
const val WAITING_FOR_ADMIN = "Waiting for you or another admin"

/** The requests to join a room whose card shows: devices wait in Devices, and a closed card stays closed. */
fun SessionState.joinCards(): List<PendingJoin> = pending.filter { it.code == null && it.requestId !in dismissedJoins }

/** The people waiting to join the rooms this device administers, above the room list. */
fun LazyListScope.joinRequestItems(session: Session, state: SessionState) {
    val joins = state.joinCards()
    if (joins.isEmpty()) return
    item(key = "waiting-header") { SectionTitle("Waiting to join") }
    items(joins, key = { it.requestId }) { request ->
        val room = state.rooms.firstOrNull { it.roomId == request.roomId }?.displayName(state.contacts) ?: "your room"
        JoinRequestRow(
            session,
            request,
            "${request.name} would like to join $room",
            Modifier.padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            onDismiss = { session.dismissJoin(request.requestId) },
        )
    }
}

/**
 * Someone waiting to join a room: who, and that any admin can answer, then the admin's two
 * answers. [onDismiss] adds a close button that hides the row.
 */
@Composable
fun JoinRequestRow(session: Session, request: PendingJoin, label: String, modifier: Modifier = Modifier, onDismiss: (() -> Unit)? = null) {
    val decision = rememberJoinDecision(session, request)
    Column(modifier.fillMaxWidth().testTag("join-request"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Avatar(request.face(), 40.dp)
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.bodyLarge)
                Text(WAITING_FOR_ADMIN, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            onDismiss?.let { DismissJoin(it) }
        }
        JoinAnswers(decision, Modifier.padding(start = 52.dp))
        decision.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    }
}

/** Closes a join request's card for the rest of the session; the request itself keeps waiting. */
@Composable
fun DismissJoin(onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onDismiss, modifier = modifier.testTag("dismiss-join")) {
        Icon(painterResource(R.drawable.ic_close), "Hide this request", tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Not now and Let them in; Terminal writes them as bracketed commands. */
@Composable
fun JoinAnswers(decision: JoinDecision, modifier: Modifier = Modifier) {
    val terminal = Buccanet.terminal
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (decision.busy) {
            CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
            return@Row
        }
        SecondaryButton(onClick = { decision.decide(false) }, modifier = Modifier.testTag("not-now")) {
            Text(if (terminal) "[ not now ]" else "Not now", maxLines = 1)
        }
        ActionButton(onClick = { decision.decide(true) }, modifier = Modifier.testTag("let-in")) {
            if (!terminal) Icon(painterResource(R.drawable.ic_person_add), null, Modifier.padding(end = 8.dp).size(18.dp))
            Text(if (terminal) "[ let in ]" else "Let them in", maxLines = 1)
        }
    }
}
