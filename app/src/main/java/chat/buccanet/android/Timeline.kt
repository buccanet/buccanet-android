package chat.buccanet.android

import uniffi.buccanet_ffi.ChatMessage
import uniffi.buccanet_ffi.Delivery
import uniffi.buccanet_ffi.MessagePage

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
) {
    /** Everything the conversation shows, oldest first. */
    val items: List<ChatMessage> get() = messages + outbox

    /** The seq of the oldest stored message held, from which the page before is read. */
    val oldestSeq: ULong? get() = messages.firstOrNull()?.seq

    /** Takes a page of stored messages: the newest one when the room opens, an older one as the person scrolls up. */
    fun withPage(page: MessagePage): Timeline {
        val known = messages.map { it.id }.toSet()
        val fresh = page.messages.filter { it.id !in known }
        val merged = (fresh + messages).distinctBy { it.seq }.sortedBy { it.seq }
        return copy(messages = merged, moreBefore = page.moreBefore, loaded = true)
    }

    /** Takes the outbox as the core lists it, after the messages events already brought. */
    fun withOutbox(queued: List<ChatMessage>): Timeline =
        queued.fold(this) { timeline, message -> timeline.took(message) }

    /**
     * Takes a message from an event or a call. A text still in the outbox replaces the outbox entry of its id, and a
     * stored one leaves the outbox for its place by seq. A stored message never goes back to the outbox, and its
     * ticks never move back.
     */
    fun took(message: ChatMessage): Timeline {
        if (message.seq == 0UL) {
            if (messages.any { it.id == message.id }) return this
            val replaced = outbox.any { it.id == message.id }
            val waiting = if (replaced) outbox.map { if (it.id == message.id) message else it } else outbox + message
            return copy(outbox = waiting)
        }
        val waiting = outbox.filterNot { it.id == message.id }
        val existing = messages.firstOrNull { it.id == message.id || it.seq == message.seq }
        if (existing != null) {
            val kept = message.copy(delivery = furthest(existing.delivery, message.delivery))
            return copy(messages = messages.map { if (it === existing) kept else it }, outbox = waiting)
        }
        val at = messages.indexOfFirst { it.seq > message.seq }.let { if (it < 0) messages.size else it }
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
}

/** The order ticks move in; a failed text sits apart, before it is sent. */
private fun Delivery?.rank(): Int = when (this) {
    null, Delivery.PENDING, Delivery.FAILED -> 0
    Delivery.SENT -> 1
    Delivery.DELIVERED -> 2
    Delivery.READ -> 3
}

/** The further of two states of a stored message, so a late or partial update never takes a tick back. */
private fun furthest(a: Delivery?, b: Delivery?): Delivery? = if (b.rank() >= a.rank()) b ?: a else a
