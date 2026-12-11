package chat.buccanet.android.ui.conversation

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import chat.buccanet.android.Session
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/** The pause in typing after which the draft is kept with the room. */
private const val DRAFT_PAUSE_MS = 400L

/**
 * What the person writes in one room. The field starts from the draft the room kept, so a draft stays with its room
 * and comes back after a restart. Sending hands the text to the outbox and empties the field at once; the field never
 * waits for the network.
 */
@Stable
class Composition(private val session: Session, val roomId: String, draft: String?) {
    val input = TextFieldState(draft.orEmpty())

    /** True while the field holds something to send; spaces and line breaks alone send nothing. */
    val ready: Boolean get() = input.text.isNotBlank()

    /** Sends the text as written. If the phone could not keep it, it comes back to an empty field. */
    fun send() {
        val text = input.text.toString()
        if (text.isBlank()) return
        input.clearText()
        session.conversations.send(roomId, text) { error ->
            if (input.text.isEmpty()) input.setTextAndPlaceCursorAtEnd(text)
            session.fail(error)
        }
    }
}

/**
 * The composition of a room, which keeps its draft with the room after a pause in typing and when the room closes,
 * and tells the others while the person writes.
 */
@OptIn(FlowPreview::class)
@Composable
fun rememberComposition(session: Session, roomId: String, draft: String?): Composition {
    val composition = remember(roomId) { Composition(session, roomId, draft) }
    val conversations = session.conversations
    LaunchedEffect(composition) {
        val texts = snapshotFlow { composition.input.text.toString() }.distinctUntilChanged().drop(1)
        launch { texts.collect { conversations.typing(roomId, it.isNotBlank()) } }
        texts.debounce(DRAFT_PAUSE_MS).collect { conversations.saveDraft(roomId, it) }
    }
    DisposableEffect(composition) {
        onDispose {
            val text = composition.input.text.toString()
            session.launch {
                conversations.saveDraft(roomId, text)
                conversations.typing(roomId, false)
            }
        }
    }
    return composition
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
