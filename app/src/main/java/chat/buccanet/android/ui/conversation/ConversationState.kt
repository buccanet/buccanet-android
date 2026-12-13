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
import chat.buccanet.android.R
import chat.buccanet.android.Refusal
import chat.buccanet.android.Session
import uniffi.buccanet_ffi.ChatMessage
import uniffi.buccanet_ffi.LinkPreview
import chat.buccanet.android.fetchPreview
import chat.buccanet.android.ui.privacy.LinkPreviews
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.flow.collectLatest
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

    /** The message the next text answers, shown as a quote over the field. */
    var replyTo by mutableStateOf<ChatMessage?>(null)

    /** The message of the person whose text the field holds for an edit. */
    var editing by mutableStateOf<ChatMessage?>(null)
        private set

    /** The preview of the first link of the text, shown over the field and sent with it. */
    var preview by mutableStateOf<LinkPreview?>(null)

    /** The link whose preview the person took off, which stays off while it stays in the text. */
    var dismissedLink: String? = null
        private set

    fun dismissPreview() {
        dismissedLink = preview?.url
        preview = null
    }

    /** What the field held before an edit took it, back once the edit is done or cancelled. */
    private var keptDraft = ""

    /** The draft as the room keeps it, so a write that changes nothing is skipped. */
    private var keptWithRoom = draft.orEmpty()

    /**
     * Keeps [text] as the room's draft once the person pauses or the room closes. A text the field no longer holds is
     * left out, as the one a send just took: the core cleared the draft in the save that queued that text.
     */
    fun keepDraft(text: String) {
        val kept = text.takeIf { it.isNotBlank() }.orEmpty()
        if (editing != null || text != input.text.toString() || kept == keptWithRoom) return
        keptWithRoom = kept
        session.conversations.keepDraft(roomId, text)
    }

    /** True while the field holds something to send; spaces and line breaks alone send nothing. */
    val ready: Boolean get() = input.text.isNotBlank()

    /** Sends the text as written, or saves the edit. If the phone could not keep a text, it comes back to the field. */
    fun send() {
        val text = input.text.toString()
        if (text.isBlank()) return
        val edited = editing
        if (edited != null) {
            finishEdit()
            if (text != edited.text) session.launch { session.changes.edit(edited, text) }
            return
        }
        val answer = replyTo?.id
        val withPreview = preview?.takeIf { text.contains(it.url) }
        input.clearText()
        keptWithRoom = ""
        replyTo = null
        preview = null
        session.conversations.send(roomId, text, answer, withPreview) { error ->
            if (input.text.isEmpty()) input.setTextAndPlaceCursorAtEnd(text)
            session.fail(error)
        }
    }

    fun startReply(message: ChatMessage) {
        if (editing != null) cancelEdit()
        replyTo = message
    }

    /** Puts a message's text in the field for an edit, keeping what the field held for after. */
    fun startEdit(message: ChatMessage) {
        if (editing == null) keptDraft = input.text.toString()
        replyTo = null
        editing = message
        input.setTextAndPlaceCursorAtEnd(message.text)
    }

    fun cancelEdit() = finishEdit()

    private fun finishEdit() {
        editing = null
        input.setTextAndPlaceCursorAtEnd(keptDraft)
        keptDraft = ""
    }

    /** An edit the relay refused: its text comes back to the field, to send again or keep. */
    fun refused(text: String) {
        editing = null
        input.setTextAndPlaceCursorAtEnd(text)
    }

    /** Puts a name the person picked in place of the `@` word before the cursor. */
    fun insertMention(query: MentionQuery, name: String) {
        input.edit { replace(query.start, query.end, "@$name ") }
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
    val context = LocalContext.current.applicationContext
    val conversations = session.conversations
    LaunchedEffect(composition) {
        val texts = snapshotFlow { composition.input.text.toString() }.distinctUntilChanged().drop(1)
        launch { texts.collect { conversations.typing(roomId, it.isNotBlank()) } }
        launch { conversations.refused.collect { refusal -> composition.takeRefusal(session, refusal) } }
        launch { texts.debounce(PREVIEW_PAUSE_MS).collectLatest { composition.followLink(context, it) } }
        texts.debounce(DRAFT_PAUSE_MS).collect { composition.keepDraft(it) }
    }
    DisposableEffect(composition) {
        onDispose {
            if (composition.editing != null) composition.cancelEdit()
            composition.keepDraft(composition.input.text.toString())
            session.launch { conversations.typing(roomId, false) }
        }
    }
    return composition
}

/** The pause in typing before a link's page is read for its preview. */
private const val PREVIEW_PAUSE_MS = 700L

/**
 * Reads the preview of the first web link of the text when the person allows link previews; a link the person took
 * the preview off stays without one. A new text cancels the reading in progress.
 */
private suspend fun Composition.followLink(context: android.content.Context, text: String) {
    if (!LinkPreviews.allowed(context) || editing != null) return
    val link = findLinks(text).firstOrNull { it.kind == LinkType.WEB }?.target
    if (link == null) {
        preview = null
        return
    }
    if (link == dismissedLink || link == preview?.url) return
    preview = fetchPreview(link)
}

/** A change of the person the relay refused tells why; a refused edit brings its text back. */
private fun Composition.takeRefusal(session: Session, refusal: Refusal) {
    if (refusal.roomId != roomId) return
    val text = refusal.text
    if (refusal.change == "edit" && text != null) {
        refused(text)
        session.notify(R.string.message_edit_refused)
    } else {
        session.notify(R.string.message_change_refused)
    }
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
