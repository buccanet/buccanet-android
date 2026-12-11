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

        // Reading the room, here or on another device, takes its notification down.
        is ClientEvent.RoomUpdated -> if (event.room.unread == 0u &&
            !event.room.markedUnread
        ) {
            alerts.clearRoom(event.room.roomId)
        }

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

/** The room of a message notification: its name in a group, none in a direct chat, and its lock. */
internal fun Session.alertRoom(roomId: String): AlertRoom {
    val room = state.value.rooms.firstOrNull { it.roomId == roomId }
    val group = room?.takeIf { it.peer == null }?.let { roomName(roomId) }
    return AlertRoom(roomId, group, locked = room?.locked == true)
}

/** A message joins its room's notification under its author. */
private fun Session.announceMessage(message: ChatMessage) {
    val text = message.text.ifBlank { context.getString(R.string.message_attachment) }
    alerts.message(
        alertRoom(message.roomId),
        AlertLine(message.authorName, message.senderDeviceId, text, atMs(message)),
    )
}

/** Someone reacted to a message of the person, in a room that notifies it: who, with what, and on which message. */
private fun Session.announceReaction(event: ClientEvent.ReactionReceived) {
    val body = context.getString(R.string.alert_reaction, event.emoji, event.excerpt)
    alerts.message(alertRoom(event.roomId), AlertLine(event.name, event.name, body, System.currentTimeMillis()))
}

private fun atMs(message: ChatMessage): Long = runCatching {
    java.time.OffsetDateTime.parse(message.at).toInstant().toEpochMilli()
}.getOrDefault(System.currentTimeMillis())

/**
 * Sends a reply typed in a notification through the outbox, starting the device first when the app was closed. The
 * notification shows the reply, or the text with Not sent when the phone could not keep it.
 */
suspend fun Session.replyFromNotification(roomId: String, text: String) {
    ensureStarted().join()
    if (client == null) return
    val room = alertRoom(roomId)
    conversations.send(roomId, text) {
        alerts.message(
            room,
            AlertLine(context.getString(R.string.alert_not_sent), NOT_SENT, text, System.currentTimeMillis()),
        )
    }
    alerts.replied(room, text)
}

/** The key of the Not sent lines of a notification. */
private const val NOT_SENT = "not-sent"

private fun Session.roomName(roomId: String): String? {
    val current = state.value
    return current.rooms.firstOrNull { it.roomId == roomId }?.displayName(current.contacts)
}
