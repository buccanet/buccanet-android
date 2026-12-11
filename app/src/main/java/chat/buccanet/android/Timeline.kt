package chat.buccanet.android

import uniffi.buccanet_ffi.ChatMessage
import uniffi.buccanet_ffi.Delivery
import uniffi.buccanet_ffi.MessagePage
import uniffi.buccanet_ffi.Quote

/**
 * The part of one room's history the conversation on screen holds: the stored messages in seq order, oldest first,
 * then the texts still in the outbox in the order they were written. Every message is known by its id, so a text
 * keeps its place and its key from the moment it is queued to the moment it is read.
 *
 * [unreadFrom] is the seq of the first message of others the person had not read when the room opened, where the
 * unread separator stays until the room closes.
 */
data class Timeline(
    val roomId: String,
    val messages: List<ChatMessage> = emptyList(),
    val outbox: List<ChatMessage> = emptyList(),
    val moreBefore: Boolean = false,
    val loaded: Boolean = false,
    val unreadFrom: ULong? = null,
    /**
     * True while the timeline holds a window of older messages around a message the person jumped to, apart from the
     * newest ones. New messages then wait for the jump back to the newest, which reads the room again.
     */
    val detached: Boolean = false,
    /** The message a jump landed on, highlighted for a moment. */
    val focus: String? = null,
    /**
     * The first message naming the person that they had not read, kept after reading the room clears it in the core,
     * until they reach it.
     */
    val mention: String? = null,
) {
    /** Everything the conversation shows, oldest first. */
    val items: List<ChatMessage> get() = messages + outbox

    /** The seq of the oldest stored message held, from which the page before is read. */
    val oldestSeq: ULong? get() = messages.firstOrNull()?.seq

    /** Takes a page of stored messages: the newest one when the room opens, an older one as the person scrolls up. */
    fun withPage(page: MessagePage): Timeline {
        val known = messages.map { it.id }.toSet()
        val fresh = page.messages.filter { it.id !in known }
        // Lines of what happened to a room can share the seq of the commit that made them, so ids tell messages apart.
        val merged = (fresh + messages).distinctBy { it.id }.sortedBy { it.seq }
        return copy(messages = merged, moreBefore = page.moreBefore, loaded = true)
    }

    /** Holds the window around a message the person jumped to in place of what it held. */
    fun window(page: MessagePage, target: String): Timeline = copy(
        messages = page.messages,
        outbox = emptyList(),
        moreBefore = page.moreBefore,
        detached = true,
        focus = target,
    )

    /** Takes the outbox as the core lists it, after the messages events already brought. */
    fun withOutbox(queued: List<ChatMessage>): Timeline =
        queued.fold(this) { timeline, message -> timeline.took(message) }

    /**
     * Takes a message from an event or a call. A text still in the outbox replaces the outbox entry of its id, and a
     * stored one leaves the outbox for its place by seq. A stored message never goes back to the outbox, and its
     * ticks never move back.
     */
    fun took(message: ChatMessage): Timeline {
        if (detached && messages.none { it.id == message.id }) return this
        if (message.seq == 0UL) {
            if (messages.any { it.id == message.id }) return this
            val replaced = outbox.any { it.id == message.id }
            val waiting = if (replaced) outbox.map { if (it.id == message.id) message else it } else outbox + message
            return copy(outbox = waiting)
        }
        val waiting = outbox.filterNot { it.id == message.id }
        val existing = messages.firstOrNull { it.id == message.id }
        if (existing != null) {
            val kept = message.copy(delivery = furthest(existing.delivery, message.delivery))
            return copy(messages = messages.map { if (it === existing) kept else it }, outbox = waiting)
        }
        val at = messages.indexOfFirst { it.seq > message.seq }.let { if (it < 0) messages.size else it }
        // A message of the same seq as others, such as a second line of one commit, goes after them.
        return copy(messages = messages.take(at) + message + messages.drop(at), outbox = waiting)
    }

    /** Moves the ticks of the person's stored messages up to what every other member received and read. */
    fun delivered(deliveredSeq: ULong, readSeq: ULong): Timeline = copy(
        messages = messages.map { message ->
            val reached = when {
                !message.own -> null
                message.seq <= readSeq -> Delivery.READ
                message.seq <= deliveredSeq -> Delivery.DELIVERED
                else -> null
            }
            if (reached == null) message else message.copy(delivery = furthest(message.delivery, reached))
        },
    )

    /** Drops a text the person discarded from the outbox. */
    fun discarded(messageId: String): Timeline = copy(outbox = outbox.filterNot { it.id == messageId })

    /**
     * Takes a changed message in place of the one of its id, as an edit, a reaction, a pin or a deletion for everyone
     * brings it. Its place and its ticks stay, and the quotes of it follow; a message the timeline does not hold is
     * left for its page.
     */
    fun changed(message: ChatMessage): Timeline {
        val swap = { it: ChatMessage ->
            when {
                it.id == message.id -> message.copy(delivery = furthest(it.delivery, message.delivery))
                it.replyTo?.id == message.id -> it.copy(replyTo = it.replyTo?.following(message))
                else -> it
            }
        }
        return copy(messages = messages.map(swap), outbox = outbox.map(swap))
    }

    /** Drops messages that left the room or that the person deleted for themselves, wherever they sit. */
    fun removed(ids: Collection<String>): Timeline {
        val gone = ids.toSet()
        return copy(messages = messages.filterNot { it.id in gone }, outbox = outbox.filterNot { it.id in gone })
    }

    /** Moves the progress of one attachment's bytes, as a Transfer event counts its chunks. */
    fun transferred(messageId: String, attachmentId: String, done: UInt, total: UInt): Timeline = changedBy(messageId) {
        val moved = it.attachments.map { a -> if (a.id == attachmentId) a.copy(done = done, total = total) else a }
        it.copy(attachments = moved)
    }

    private fun changedBy(messageId: String, change: (ChatMessage) -> ChatMessage): Timeline {
        val swap = { it: ChatMessage -> if (it.id == messageId) change(it) else it }
        return copy(messages = messages.map(swap), outbox = outbox.map(swap))
    }
}

/** A quote follows the message it shows: an edit changes its excerpt, a deletion for everyone marks it deleted. */
private fun Quote.following(message: ChatMessage): Quote =
    copy(excerpt = if (message.deleted) "" else message.text, deleted = message.deleted)

/** The order ticks move in; a failed text sits apart, before it is sent. */
private fun Delivery?.rank(): Int = when (this) {
    null, Delivery.PENDING, Delivery.FAILED -> 0
    Delivery.SENT -> 1
    Delivery.DELIVERED -> 2
    Delivery.READ -> 3
}

/** The further of two states of a stored message, so a late or partial update never takes a tick back. */
private fun furthest(a: Delivery?, b: Delivery?): Delivery? = if (b.rank() >= a.rank()) b ?: a else a
