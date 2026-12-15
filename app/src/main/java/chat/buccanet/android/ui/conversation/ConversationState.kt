package chat.buccanet.android.ui.conversation

import uniffi.buccanet_ffi.RoomInfo
import uniffi.buccanet_ffi.Quote
import uniffi.buccanet_ffi.textMaxChars
import java.text.NumberFormat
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
 * What the person writes in one room. The field and the reply bar start from the draft the room kept, its text and the
 * message it answers, so both stay with the room and come back after a restart. Sending hands the text to the outbox
 * and empties the field at once; the field never waits for the network.
 */
@Stable
class Composition(private val session: Session, val roomId: String, draft: String?, draftReply: Quote?) {
    val input = TextFieldState(draft.orEmpty())

    /** The core's limit on a text, which the field stops at; a paste cut there says so. */
    val limit = TextLimit(textMaxChars().toInt()) {
        session.notify(R.string.composer_text_cut, NumberFormat.getIntegerInstance().format(textMaxChars().toLong()))
    }

    /**
     * The message the next text answers, shown as a quote over the field. One the room kept with its draft may have
     * been deleted since, or be out of this phone's reach, and the bar says so.
     */
    var replyTo by mutableStateOf(draftReply)
        private set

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

    /** What the field and the reply bar held before an edit took them, back once the edit is done or cancelled. */
    private var keptDraft = ""
    private var keptReply: Quote? = null

    /** The draft as the room keeps it, so a write that changes nothing is skipped. */
    private var keptWithRoom = keptDraft(draft, draftReply?.id)

    /**
     * Keeps [text] and the reply as the room's draft once the person pauses or the room closes. A text the field no
     * longer holds is left out, as the one a send just took: the core cleared the draft in the save that queued it.
     */
    fun keepDraft(text: String) {
        if (editing != null || text != input.text.toString()) return
        val kept = keptDraft(text, replyTo?.id)
        if (kept == keptWithRoom) return
        keptWithRoom = kept
        session.conversations.keepDraft(roomId, text, kept.replyTo)
    }

    /** The person picked a message to answer: the room keeps it with the draft at once. */
    fun startReply(message: ChatMessage) {
        if (editing != null) cancelEdit()
        replyTo = message.asQuote()
        keepDraft(input.text.toString())
    }

    /** The person took the reply off, or a voice message or photos took it: the room's draft drops it at once. */
    fun dropReply() {
        replyTo = null
        keepDraft(input.text.toString())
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
        keptWithRoom = KeptDraft(null, null)
        replyTo = null
        preview = null
        session.conversations.send(roomId, text, answer, withPreview) { error ->
            if (input.text.isEmpty()) input.setTextAndPlaceCursorAtEnd(text)
            session.fail(error)
        }
    }

    /** Puts a message's text in the field for an edit, keeping what the field and the reply bar held for after. */
    fun startEdit(message: ChatMessage) {
        if (editing == null) {
            keptDraft = input.text.toString()
            keptReply = replyTo
        }
        replyTo = null
        editing = message
        input.setTextAndPlaceCursorAtEnd(message.text)
    }

    fun cancelEdit() = finishEdit()

    private fun finishEdit() {
        editing = null
        input.setTextAndPlaceCursorAtEnd(keptDraft)
        replyTo = keptReply
        keptDraft = ""
        keptReply = null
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
fun rememberComposition(session: Session, room: RoomInfo): Composition {
    val roomId = room.roomId
    val composition = remember(roomId) { Composition(session, roomId, room.draft, room.draftReply) }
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

/** A draft as the room keeps it: the text, blank counting as none, and the message it answers. */
private data class KeptDraft(val text: String?, val replyTo: String?)

private fun keptDraft(text: String?, replyTo: String?) = KeptDraft(text?.takeIf { it.isNotBlank() }, replyTo)

/** A message as the reply bar quotes it, as the core quotes a message an answer names. */
private fun ChatMessage.asQuote() =
    Quote(id = id, authorName = authorName, excerpt = text, available = true, deleted = false, own = own, origin = null)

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
