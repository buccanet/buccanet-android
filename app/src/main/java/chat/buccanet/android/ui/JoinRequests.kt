package chat.buccanet.android.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.SessionState
import chat.buccanet.android.failureText
import chat.buccanet.android.ui.rooms.JOIN_REQUESTS_HEADER
import chat.buccanet.android.ui.theme.ActionButton
import chat.buccanet.android.ui.theme.Buccanet
import chat.buccanet.android.ui.theme.SecondaryButton
import chat.buccanet.android.ui.theme.SectionTitle
import chat.buccanet.android.ui.theme.Spacing
import chat.buccanet.android.ui.theme.commandLabel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import uniffi.buccanet_ffi.PendingJoin

/** The avatar of a join request row, whose answers line up under the name beside it. */
private val RequestAvatar = 40.dp

/** The spinner that stands in for the answers while the relay replies. */
private val AnswerSpinner = 24.dp

/**
 * The admin's answer to someone waiting to join. The relay takes a moment, so the answer shows as
 * busy until it replies, and a failure stays next to the request.
 */
@Stable
class JoinDecision(private val session: Session, private val request: PendingJoin, private val scope: CoroutineScope) {
    var busy by mutableStateOf(false)
        private set

    /** The resource id of the sentence about the last failed answer, or null. */
    @get:StringRes
    var error by mutableStateOf<Int?>(null)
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

/** The requests to join a room whose card shows: devices wait in Devices, and a closed card stays closed. */
fun SessionState.joinCards(): List<PendingJoin> = pending.filter { it.code == null && it.requestId !in dismissedJoins }

/** The people waiting to join the rooms this device administers, above the room list. */
fun LazyListScope.joinRequestItems(session: Session, state: SessionState) {
    val joins = state.joinCards()
    if (joins.isEmpty()) return
    item(key = JOIN_REQUESTS_HEADER) { SectionTitle(stringResource(R.string.join_requests_waiting_header)) }
    items(joins, key = { it.requestId }) { request ->
        val room = state.rooms.firstOrNull { it.roomId == request.roomId }?.displayName()
            ?: stringResource(R.string.join_requests_your_room)
        JoinRequestRow(
            session,
            request,
            stringResource(R.string.join_requests_would_like_to_join_room, request.name, room),
            Modifier.padding(start = Spacing.L, end = Spacing.XS, top = Spacing.S, bottom = Spacing.S),
            onDismiss = { session.dismissJoin(request.requestId) },
        )
    }
}

/**
 * Someone waiting to join a room: who, and that any admin can answer, then the admin's two
 * answers. [onDismiss] adds a close button that hides the row.
 */
@Composable
fun JoinRequestRow(
    session: Session,
    request: PendingJoin,
    label: String,
    modifier: Modifier = Modifier,
    onDismiss: (() -> Unit)? = null,
) {
    val decision = rememberJoinDecision(session, request)
    Column(modifier.fillMaxWidth().testTag("join-request"), verticalArrangement = Arrangement.spacedBy(Spacing.S)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.M)) {
            Avatar(request.face(), RequestAvatar)
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.bodyLarge)
                WaitingForAdmin()
            }
            onDismiss?.let { DismissJoin(it) }
        }
        JoinAnswers(decision, Modifier.padding(start = RequestAvatar + Spacing.M))
        JoinError(decision)
    }
}

/** The line under a request that says any admin can answer it. */
@Composable
fun WaitingForAdmin() {
    Text(
        stringResource(R.string.join_requests_waiting_for_admin),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** The sentence about a failed answer, under the request it belongs to. */
@Composable
fun JoinError(decision: JoinDecision) {
    decision.error?.let {
        Text(stringResource(it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
    }
}

/** Closes a join request's card for the rest of the session; the request itself keeps waiting. */
@Composable
fun DismissJoin(onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onDismiss, modifier = modifier.testTag("dismiss-join")) {
        Icon(
            painterResource(R.drawable.ic_close),
            stringResource(R.string.join_requests_hide),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Not now and Let them in; Terminal writes them as bracketed commands. */
@Composable
fun JoinAnswers(decision: JoinDecision, modifier: Modifier = Modifier) {
    val terminal = Buccanet.terminal
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(Spacing.S),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (decision.busy) {
            CircularProgressIndicator(Modifier.size(AnswerSpinner), strokeWidth = 2.dp)
            return@Row
        }
        SecondaryButton(onClick = { decision.decide(false) }, modifier = Modifier.testTag("not-now")) {
            Text(commandLabel(stringResource(R.string.common_not_now)), maxLines = 1)
        }
        ActionButton(onClick = { decision.decide(true) }, modifier = Modifier.testTag("let-in")) {
            if (!terminal) {
                Icon(
                    painterResource(R.drawable.ic_person_add),
                    null,
                    Modifier.padding(end = Spacing.S).size(ButtonDefaults.IconSize),
                )
            }
            val label = if (terminal) R.string.join_requests_let_in else R.string.join_requests_let_them_in
            Text(commandLabel(stringResource(label)), maxLines = 1)
        }
    }
}
