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
        alerts.joinRequest("A device asks to join your devices", "${request.name} shows the code $code. Open Devices to let it in.", request.roomId, request.requestId)
        return
    }
    alerts.joinRequest("${request.name} asks to join", "Open ${roomName(request.roomId) ?: "your room"} to let them in or decline.", request.roomId, request.requestId)
}

/** A direct chat is titled by the author alone; a room by the author and its name. */
private fun Session.announceMessage(message: ChatMessage) {
    val room = state.value.rooms.firstOrNull { it.roomId == message.roomId }
    val name = room?.takeIf { it.peer == null }?.let { roomName(it.roomId) }
    val title = name?.let { "${message.authorName} in $it" } ?: message.authorName
    alerts.message(title, message.text, message.roomId, "${message.roomId}/${message.seq}")
}

private fun Session.roomName(roomId: String): String? {
    val current = state.value
    return current.rooms.firstOrNull { it.roomId == roomId }?.displayName(current.contacts)
}
