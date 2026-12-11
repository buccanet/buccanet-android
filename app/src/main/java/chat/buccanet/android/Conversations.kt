package chat.buccanet.android

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import uniffi.buccanet_ffi.ChatMessage
import uniffi.buccanet_ffi.ClientEvent

/** Messages read per page: the newest page when a room opens, then one more each time the person nears the top. */
private const val PAGE = 50u

/** The most messages the first page reads to reach the first unread one, the core's own page limit. */
private const val FIRST_PAGE_MAX = 200u

/** A text the person sent, waiting for its turn in the outbox, and what happens if the phone cannot keep it. */
private class Queued(val roomId: String, val text: String, val onRefused: (Throwable) -> Unit)

/**
 * The conversation on screen and what the person writes in it. The room opens on the history the phone holds,
 * without the network, a page at a time; texts go through the core's outbox in the order they were written; the
 * draft and the typing signal follow the composer.
 */
class Conversations internal constructor(private val session: Session) {
    private val mutable = MutableStateFlow<Timeline?>(null)

    /** The history of the open room, or null while no room is open. */
    val timeline: StateFlow<Timeline?> = mutable

    /** One reader takes the texts in the order the send button was pressed, so rapid sends keep their order. */
    private val sends = Channel<Queued>(Channel.UNLIMITED)

    internal suspend fun runQueue() {
        for (queued in sends) {
            val instance = session.client ?: continue
            runCatching { session.core { instance.queueText(queued.roomId, queued.text) } }
                .onSuccess { message -> took(message) }
                .onFailure(queued.onRefused)
        }
    }

    /**
     * Opens a room on its newest page. With unread messages, the page reaches back to the first of them, where the
     * conversation then starts. Events arriving meanwhile land in the same timeline.
     */
    suspend fun open(roomId: String) {
        val instance = session.client ?: return
        val room = session.state.value.rooms.firstOrNull { it.roomId == roomId } ?: return
        mutable.value = Timeline(roomId)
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

    /** Puts a text in the outbox behind the ones sent before it. [onRefused] runs if the phone could not keep it. */
    fun send(roomId: String, text: String, onRefused: (Throwable) -> Unit) {
        sends.trySend(Queued(roomId, text, onRefused))
    }

    suspend fun retry(message: ChatMessage) {
        val instance = session.client ?: return
        runCatching { session.core { instance.retryMessage(message.roomId, message.id) } }
            .onSuccess { took(it) }
            .onFailure(session::fail)
    }

    suspend fun discard(message: ChatMessage) {
        val instance = session.client ?: return
        runCatching { session.core { instance.discardMessage(message.roomId, message.id) } }
            .onSuccess { update(message.roomId) { it.discarded(message.id) }; session.roomsChanged() }
            .onFailure(session::fail)
    }

    /** Keeps the draft with the room, as written; the room list shows it and the room restores it. */
    suspend fun saveDraft(roomId: String, text: String) {
        val instance = session.client ?: return
        runCatching { session.core { instance.setDraft(roomId, text) } }
            .onFailure { android.util.Log.w("buccanet", "the draft was not kept", it) }
    }

    /** Tells the room the person is writing, or stopped; the core paces the signal. */
    suspend fun typing(roomId: String, active: Boolean) {
        val instance = session.client ?: return
        runCatching { session.core { instance.setTyping(roomId, active) } }
    }

    /** Takes the events that change a timeline: new messages, the outbox's progress and the ticks. */
    internal suspend fun apply(event: ClientEvent) {
        when (event) {
            is ClientEvent.Message -> took(event.message)
            is ClientEvent.Outgoing -> took(event.message)
            is ClientEvent.Delivery -> update(event.roomId) { it.delivered(event.deliveredSeq, event.readSeq) }
            // Shared history lands before the newest messages, so the open room reads its newest page again.
            is ClientEvent.HistoryImported -> if (mutable.value?.roomId == event.roomId) open(event.roomId)
            else -> Unit
        }
    }

    private fun took(message: ChatMessage) {
        update(message.roomId) { it.took(message) }
        session.roomsChanged()
    }

    private fun update(roomId: String, change: (Timeline) -> Timeline) =
        mutable.update { current -> if (current?.roomId == roomId) change(current) else current }
}
