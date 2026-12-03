package chat.buccanet.android.ui.conversation

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import chat.buccanet.android.Session
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The draft of a room and the texts on their way. A text shows at once as Sending; a failure puts
 * it back in the draft and tells the person why.
 */
@Stable
class Outbox(private val session: Session, private val roomId: String, private val scope: CoroutineScope) {
    val outgoing = mutableStateListOf<Outgoing>()
    val draft = TextFieldState()

    /** True while the draft holds something to send. */
    val ready: Boolean get() = draft.text.isNotBlank()

    fun send() {
        val pending = Outgoing(draft.text.trim().toString())
        if (pending.text.isEmpty()) return
        draft.clearText()
        outgoing.add(pending)
        scope.launch {
            runCatching { session.send(roomId, pending.text) }.onFailure {
                draft.setTextAndPlaceCursorAtEnd(pending.text)
                session.fail(it)
            }
            outgoing.remove(pending)
        }
    }
}

@Composable
fun rememberOutbox(session: Session, roomId: String): Outbox {
    val scope = rememberCoroutineScope()
    return remember(roomId) { Outbox(session, roomId, scope) }
}

/** Making a room's invite link: the relay takes a moment, so the control shows a spinner meanwhile. */
@Stable
class Invites(private val session: Session, private val roomId: String, private val scope: CoroutineScope) {
    var busy by mutableStateOf(false)
        private set

    /** The link to show, once made. */
    var link by mutableStateOf<String?>(null)

    fun start() {
        if (busy) return
        busy = true
        scope.launch {
            runCatching { session.invite(roomId) }.onSuccess { link = it }.onFailure { session.fail(it) }
            busy = false
        }
    }
}

@Composable
fun rememberInvites(session: Session, roomId: String): Invites {
    val scope = rememberCoroutineScope()
    return remember(roomId) { Invites(session, roomId, scope) }
}
