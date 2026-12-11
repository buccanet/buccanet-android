package chat.buccanet.android

import chat.buccanet.android.ui.displayName
import uniffi.buccanet_ffi.ChatMessage
import uniffi.buccanet_ffi.ClientEvent
import uniffi.buccanet_ffi.PendingJoin

/**
 * What the session tells the person through system notifications. Every join request is
 * announced. A message is when the core says it notifies, by its author and the room's choices,
 * and its room is not on screen.
 */
internal suspend fun Session.announce(event: ClientEvent) {
    when (event) {
        is ClientEvent.JoinRequested -> announceJoin(event.request)
        is ClientEvent.Message -> if (!(foreground && onScreen == event.message.roomId) && notifies(event.message)) {
            announceMessage(event.message)
        }
        is ClientEvent.ReactionReceived -> if (!(foreground && onScreen == event.roomId)) announceReaction(event)
        else -> Unit
    }
}

private suspend fun Session.notifies(message: ChatMessage): Boolean {
    val instance = client ?: return false
    return core { instance.notifies(message) }
}

private fun Session.announceJoin(request: PendingJoin) {
    val code = request.code
    if (code != null) {
        val title = context.getString(R.string.alert_device_join_title)
        val body = context.getString(R.string.alert_device_join_body, request.name, code)
        alerts.joinRequest(title, body, request.roomId, request.requestId)
        return
    }
    val title = context.getString(R.string.alert_join_title, request.name)
    val room = roomName(request.roomId)
    val body = room?.let { context.getString(R.string.alert_join_body, it) }
        ?: context.getString(R.string.alert_join_body_unnamed)
    alerts.joinRequest(title, body, request.roomId, request.requestId)
}

/** A direct chat is titled by the author alone; a room by the author and its name. */
private fun Session.announceMessage(message: ChatMessage) {
    val room = state.value.rooms.firstOrNull { it.roomId == message.roomId }
    val name = room?.takeIf { it.peer == null }?.let { roomName(it.roomId) }
    val title = name?.let { context.getString(R.string.alert_message_in_room, message.authorName, it) }
        ?: message.authorName
    alerts.message(title, message.text, message.roomId, "${message.roomId}/${message.seq}")
}

/** Someone reacted to a message of the person, in a room that notifies it: who, with what, and on which message. */
private fun Session.announceReaction(event: ClientEvent.ReactionReceived) {
    val body = context.getString(R.string.alert_reaction, event.emoji, event.excerpt)
    alerts.message(event.name, body, event.roomId, "${event.roomId}/reaction/${event.messageId}")
}

private fun Session.roomName(roomId: String): String? {
    val current = state.value
    return current.rooms.firstOrNull { it.roomId == roomId }?.displayName(current.contacts)
}
