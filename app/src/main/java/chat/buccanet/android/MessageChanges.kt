package chat.buccanet.android

import uniffi.buccanet_ffi.RoomInfo
import uniffi.buccanet_ffi.ChatMessage
import uniffi.buccanet_ffi.MessageActions
import uniffi.buccanet_ffi.ReactionDetail
import uniffi.buccanet_ffi.Receipt

/** How long a pin lasts: the three choices the pin dialog offers. */
enum class PinLength(val ms: ULong) {
    DAY(24UL * 3_600_000UL),
    WEEK(7UL * 24UL * 3_600_000UL),
    MONTH(30UL * 24UL * 3_600_000UL),
}

/**
 * What the person does to a message that is already in a room: reply, edit, delete, react, pin, star and forward,
 * and the details behind a message. Each change shows at once through the message the core returns, and a refusal
 * of the relay comes back as a [Refusal] of [Conversations].
 */
class MessageChanges internal constructor(private val session: Session) {
    private val conversations get() = session.conversations

    /** What the person may do with a message now; nothing when the phone cannot say. */
    suspend fun actions(message: ChatMessage): MessageActions? {
        val instance = session.client ?: return null
        return runCatching { session.core { instance.messageActions(message.roomId, message.id) } }.getOrNull()
    }

    /** Replaces the text of a message of the person; the bubble changes in place and reads Edited. */
    suspend fun edit(message: ChatMessage, text: String) = change { instance ->
        instance.editMessage(message.roomId, message.id, text)
    }

    /** Sets the person's reaction, replacing the one it had; the same emoji again, or an empty one, takes it back. */
    suspend fun react(message: ChatMessage, emoji: String) {
        val mine = message.reactions.firstOrNull { it.mine }?.emoji
        val chosen = if (emoji == mine) "" else emoji
        change { instance -> instance.react(message.roomId, message.id, chosen) }
    }

    suspend fun star(message: ChatMessage, starred: Boolean) = change { instance ->
        instance.setStarred(message.roomId, message.id, starred)
    }

    /** Pins a message for every member for [length], or unpins it with none. */
    suspend fun pin(message: ChatMessage, length: PinLength?) = change { instance ->
        instance.pinMessage(message.roomId, message.id, length?.ms ?: 0UL)
    }

    /** Turns a message into "This message was deleted" for every member. */
    suspend fun deleteForEveryone(message: ChatMessage) {
        val instance = session.client ?: return
        runCatching { session.core { instance.deleteForEveryone(message.roomId, message.id) } }
            .onFailure(session::fail)
    }

    /** Hides a message on the person's devices; [undoDeleteForMe] brings it back. */
    suspend fun deleteForMe(message: ChatMessage): Boolean {
        val instance = session.client ?: return false
        return runCatching { session.core { instance.deleteForMe(message.roomId, message.id) } }
            .onSuccess { conversations.removed(message.roomId, listOf(message.id)) }
            .onFailure(session::fail)
            .isSuccess
    }

    suspend fun undoDeleteForMe(message: ChatMessage) {
        val instance = session.client ?: return
        runCatching { session.core { instance.undoDeleteForMe(message.roomId, message.id) } }
            .onSuccess { conversations.restored(message) }
            .onFailure(session::fail)
    }

    /** Sends a copy of a message, marked Forwarded, to each room chosen. */
    suspend fun forward(messages: List<ChatMessage>, rooms: List<String>) {
        val instance = session.client ?: return
        runCatching {
            messages.forEach { message ->
                session.core { instance.forwardMessage(message.roomId, message.id, rooms) }
            }
        }.onFailure(session::fail)
        session.roomsChanged()
    }

    /**
     * Opens the direct chat with a message's author, the message quoted in its draft, for a private reply. Null when
     * the core refused, which the notice says.
     */
    suspend fun openPrivateReply(message: ChatMessage): RoomInfo? {
        val instance = session.client ?: return null
        return runCatching { session.core { instance.openPrivateReply(message.roomId, message.id) } }
            .onFailure(session::fail).getOrNull()
    }

    /** Who reacted to a message and with what. */
    suspend fun reactions(message: ChatMessage): List<ReactionDetail> {
        val instance = session.client ?: return emptyList()
        return runCatching { session.core { instance.reactions(message.roomId, message.id) } }.getOrDefault(emptyList())
    }

    /** How far each other member got with a message of the person. */
    suspend fun receipts(message: ChatMessage): List<Receipt> {
        val instance = session.client ?: return emptyList()
        return runCatching { session.core { instance.receipts(message.roomId, message.id) } }.getOrDefault(emptyList())
    }

    /** The messages the person starred in every room, newest first. */
    suspend fun starred(): List<ChatMessage> {
        val instance = session.client ?: return emptyList()
        return session.core { instance.starredMessages() }
    }

    private suspend fun change(call: suspend (uniffi.buccanet_ffi.BuccanetClient) -> ChatMessage) {
        val instance = session.client ?: return
        runCatching { session.core { call(instance) } }
            .onSuccess { conversations.changed(it) }
            .onFailure(session::fail)
    }
}
