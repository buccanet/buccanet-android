package chat.buccanet.android

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import uniffi.buccanet_ffi.ChatMessage
import uniffi.buccanet_ffi.LinkPreview
import uniffi.buccanet_ffi.ClientEvent

/** Messages read per page: the newest page when a room opens, then one more each time the person nears the top. */
private const val PAGE = 50u

/** The most messages the first page reads to reach the first unread one, the core's own page limit. */
private const val FIRST_PAGE_MAX = 200u

/** The messages a jump reads on each side of its target. */
private const val WINDOW_RADIUS = 25u

/** How many pages back a jump reads to reach a message before it holds the window around it alone. */
private const val JUMP_PAGES = 4

/** What the person wrote in a room, taken by the core in the order it was written. */
private sealed interface Written

/**
 * A text the person sent, waiting for its turn in the outbox, the message it answers, and what happens if the phone
 * cannot keep it.
 */
private class Queued(
    val roomId: String,
    val text: String,
    val replyTo: String?,
    val preview: LinkPreview?,
    val onRefused: (Throwable) -> Unit,
) : Written

/** The draft a room keeps, as the person left it, with the message it answers. */
private class Draft(val roomId: String, val text: String, val replyTo: String?) : Written

/** A change the relay refused: an edit brings its text back to the composer. */
data class Refusal(val roomId: String, val messageId: String, val change: String, val text: String?, val reason: String)

/**
 * The conversation on screen and what the person writes in it. The room opens on the history the phone holds,
 * without the network, a page at a time; texts go through the core's outbox in the order they were written; the
 * draft and the typing signal follow the composer.
 */
class Conversations internal constructor(private val session: Session) {
    private val mutable = MutableStateFlow<Timeline?>(null)

    /** The history of the open room, or null while no room is open. */
    val timeline: StateFlow<Timeline?> = mutable

    private val refusals = MutableSharedFlow<Refusal>(extraBufferCapacity = 8)
    private val deliveryCount = MutableStateFlow(0)

    /** Counts the Delivery events, so a message's info reads its receipts again as members receive and read it. */
    val deliveries: StateFlow<Int> = deliveryCount

    /** Changes the relay refused, for the composer of their room. */
    val refused: SharedFlow<Refusal> = refusals

    /**
     * One reader takes the texts and the drafts in the order the person wrote them, so rapid sends keep their order
     * and a draft written before a send reaches the core before the text, which clears it in the same save.
     */
    private val written = Channel<Written>(Channel.UNLIMITED)

    internal suspend fun runQueue() {
        for (item in written) {
            val instance = session.client ?: continue
            when (item) {
                is Queued -> runCatching { session.core { traced("Buccanet queue") { queue(instance, item) } } }
                    .onSuccess { message -> took(message) }
                    .onFailure(item.onRefused)

                is Draft -> runCatching { session.core { instance.setDraft(item.roomId, item.text, item.replyTo) } }
                    .onFailure { android.util.Log.w("buccanet", "the draft was not kept", it) }
            }
        }
    }

    /** A text goes with its link's preview when it has one, as an answer when it answers a message. */
    private suspend fun queue(instance: uniffi.buccanet_ffi.BuccanetClient, queued: Queued): ChatMessage {
        val reply = queued.replyTo
        val preview = queued.preview
        return when {
            preview != null -> instance.queueWithPreview(queued.roomId, queued.text, reply, preview)
            reply != null -> instance.queueReply(queued.roomId, queued.text, reply)
            else -> instance.queueText(queued.roomId, queued.text)
        }
    }

    /**
     * Opens a room on its newest page. With unread messages, the page reaches back to the first of them, where the
     * conversation then starts. Events arriving meanwhile land in the same timeline.
     */
    suspend fun open(roomId: String) {
        val instance = session.client ?: return
        val room = session.state.value.rooms.firstOrNull { it.roomId == roomId } ?: return
        mutable.value = Timeline(roomId, mention = room.firstUnreadMention)
        val limit = (room.unread + PAGE).coerceAtMost(FIRST_PAGE_MAX)
        val page = runCatching { session.core { instance.messagesPage(roomId, null, limit) } }
            .onFailure { android.util.Log.w("buccanet", "the room's history could not be read", it) }
            .getOrNull() ?: return
        val queued = runCatching { session.core { instance.outbox(roomId) } }.getOrDefault(emptyList())
        val firstUnread = page.messages.firstOrNull { !it.own && it.seq > room.readSeq }?.seq
        val unreadFrom = firstUnread.takeIf { room.unread > 0u }
        update(roomId) { it.withPage(page).withOutbox(queued).copy(unreadFrom = unreadFrom) }
    }

    /** Leaves the room: its timeline goes, and the next opening reads it again from the phone. */
    fun close(roomId: String) {
        if (mutable.value?.roomId == roomId) mutable.value = null
    }

    /** Reads the page before the oldest message held, when there is one. */
    suspend fun loadOlder(roomId: String) {
        val instance = session.client ?: return
        val current = mutable.value?.takeIf { it.roomId == roomId && it.loaded && it.moreBefore } ?: return
        val before = current.oldestSeq ?: return
        val page = runCatching { session.core { instance.messagesPage(roomId, before, PAGE) } }.getOrNull() ?: return
        update(roomId) { it.withPage(page) }
    }

    /**
     * Puts a text in the outbox behind the ones sent before it, as an answer to [replyTo] when it names a message.
     * [onRefused] runs if the phone could not keep it.
     */
    fun send(
        roomId: String,
        text: String,
        replyTo: String? = null,
        preview: LinkPreview? = null,
        onRefused: (Throwable) -> Unit,
    ) {
        written.trySend(Queued(roomId, text, replyTo, preview, onRefused))
    }

    /**
     * Brings a message into view: the timeline marks it when it holds it, reads a few older pages to reach it, and
     * otherwise holds the window around it alone. False when the phone does not hold the message.
     */
    suspend fun jumpTo(roomId: String, messageId: String): Boolean {
        val instance = session.client ?: return false
        repeat(JUMP_PAGES) {
            val current = mutable.value?.takeIf { it.roomId == roomId } ?: return false
            if (current.items.any { it.id == messageId }) {
                update(roomId) { it.copy(focus = messageId) }
                return true
            }
            if (!current.moreBefore || current.detached) return@repeat
            loadOlder(roomId)
        }
        if (mutable.value?.items?.any { it.id == messageId } == true) {
            update(roomId) { it.copy(focus = messageId) }
            return true
        }
        val page = runCatching { session.core { instance.messageWindow(roomId, messageId, WINDOW_RADIUS) } }
            .getOrNull()?.takeIf { page -> page.messages.any { it.id == messageId } } ?: return false
        update(roomId) { it.window(page, messageId) }
        return true
    }

    /** The highlight of a message the person jumped to has faded. */
    fun focusShown(roomId: String) = update(roomId) { shown ->
        shown.copy(focus = null, mention = shown.mention.takeIf { it != shown.focus })
    }

    /** Keeps the first unread message naming the person before reading the room clears it, until they reach it. */
    internal fun keepMention(roomId: String, messageId: String) =
        update(roomId) { if (it.mention == null) it.copy(mention = messageId) else it }

    /** The person saw the message naming them. */
    fun mentionReached(roomId: String) = update(roomId) { it.copy(mention = null) }

    /** Comes back from a window of older messages to the newest ones. */
    suspend fun backToNewest(roomId: String) {
        if (mutable.value?.takeIf { it.roomId == roomId }?.detached == true) open(roomId)
    }

    /** Shows a message the person just put in the outbox by another way than a text, such as attachments. */
    internal fun sent(message: ChatMessage) = took(message)

    /** Takes a message a change returned, in place of the one of its id. */
    internal fun changed(message: ChatMessage) {
        update(message.roomId) { it.changed(message) }
        session.roomsChanged()
    }

    /** Takes messages out of the open room, as a deletion for the person or a disappearing timer does. */
    internal fun removed(roomId: String, ids: Collection<String>) {
        update(roomId) { it.removed(ids) }
        session.roomsChanged()
    }

    /** Puts back a message the person deleted for themselves and then took back, at its place by seq. */
    internal fun restored(message: ChatMessage) = update(message.roomId) { it.took(message) }

    suspend fun retry(message: ChatMessage) {
        val instance = session.client ?: return
        runCatching { session.core { instance.retryMessage(message.roomId, message.id) } }
            .onSuccess { took(it) }
            .onFailure(session::fail)
    }

    suspend fun discard(message: ChatMessage) {
        val instance = session.client ?: return
        runCatching { session.core { instance.discardMessage(message.roomId, message.id) } }
            .onSuccess {
                update(message.roomId) { it.discarded(message.id) }
                session.roomsChanged()
            }
            .onFailure(session::fail)
    }

    /**
     * Keeps the draft with the room, as written, and the message it answers, behind the texts sent before it; the
     * room list shows it.
     */
    fun keepDraft(roomId: String, text: String, replyTo: String?) {
        written.trySend(Draft(roomId, text, replyTo))
    }

    /** Tells the room the person is writing, or stopped; the core paces the signal. */
    suspend fun typing(roomId: String, active: Boolean) {
        val instance = session.client ?: return
        runCatching { session.core { instance.setTyping(roomId, active) } }
    }

    /** Tells the room the person is recording a voice message, or stopped; the core keeps it apart from typing. */
    suspend fun recording(roomId: String, active: Boolean) {
        val instance = session.client ?: return
        runCatching { session.core { instance.setRecording(roomId, active) } }
    }

    /** Takes the events that change a timeline: new messages, the outbox's progress and the ticks. */
    internal suspend fun apply(event: ClientEvent) {
        when (event) {
            is ClientEvent.Message -> took(event.message)

            is ClientEvent.Outgoing -> took(event.message)

            is ClientEvent.Delivery -> {
                update(event.roomId) { it.delivered(event.deliveredSeq, event.readSeq) }
                deliveryCount.update { it + 1 }
            }

            // Shared history lands before the newest messages, so the open room reads its newest page again.
            is ClientEvent.HistoryImported -> if (mutable.value?.roomId == event.roomId) open(event.roomId)

            is ClientEvent.MessageUpdated -> changed(event.message)

            is ClientEvent.MessagesRemoved -> removed(event.roomId, event.ids)

            is ClientEvent.Transfer -> update(event.roomId) {
                it.transferred(event.messageId, event.attachmentId, event.done, event.total)
            }

            is ClientEvent.ChangeRefused -> refusals.tryEmit(event.refusal())

            else -> Unit
        }
    }

    private fun ClientEvent.ChangeRefused.refusal() = Refusal(roomId, messageId, change, text, reason)

    private fun took(message: ChatMessage) {
        update(message.roomId) { it.took(message) }
        session.roomsChanged()
    }

    private fun update(roomId: String, change: (Timeline) -> Timeline) =
        mutable.update { current -> if (current?.roomId == roomId) change(current) else current }
}
