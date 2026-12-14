package chat.buccanet.android

import kotlinx.coroutines.flow.update
import uniffi.buccanet_ffi.Activity
import uniffi.buccanet_ffi.ClientEvent
import uniffi.buccanet_ffi.RoomInfo

/** A member's newest activity replaces the one it had in its room. */
private fun Map<String, List<Activity>>.with(roomId: String, activity: Activity): Map<String, List<Activity>> =
    this + (roomId to (this[roomId].orEmpty().filterNot { it.deviceId == activity.deviceId } + activity))

/**
 * Takes one event of the core into the session's state: the open conversation first, then the rooms, the people,
 * the join requests and the link to the relay. Notifications go out before.
 */
internal suspend fun Session.apply(event: ClientEvent) {
    announce(event)
    conversations.apply(event)
    remind(event)
    when (event) {
        is ClientEvent.ListsUpdated -> mutable.update { it.copy(lists = event.lists) }

        is ClientEvent.JoinRequested -> mutable.update {
            it.copy(pending = it.pending.filterNot { p -> p.requestId == event.request.requestId } + event.request)
        }

        // A room update also brings profiles and photos. Profiles name the person's devices, and
        // a photo set on another of them becomes this device's photo.
        is ClientEvent.RoomUpdated -> {
            updated(event.room)
            people.refreshDevices()
            photos.refreshOwn()
        }

        is ClientEvent.JoinedRoom, is ClientEvent.LeftRoom -> {
            if (event is ClientEvent.LeftRoom && event.unsent.isNotEmpty()) {
                leftUnsent(Unsent(event.title, event.unsent))
            }
            refreshRooms()
            people.refreshDevices()
            photos.refreshOwn()
        }

        is ClientEvent.HistoryImported -> {
            val count = event.count.toInt()
            val words = context.resources.getQuantityString(R.plurals.app_history_shared, count, event.sharedBy, count)
            notify(words)
        }

        is ClientEvent.JoinRejected -> {
            refreshRooms()
            notify(R.string.app_join_declined)
        }

        is ClientEvent.JoinClosed -> closeJoin(event.requestId)

        is ClientEvent.Connection -> mutable.update { it.copy(live = event.live) }

        is ClientEvent.Activity ->
            mutable.update { it.copy(activity = it.activity.with(event.roomId, event.activity)) }

        // The run loop reconnects by itself. The live state shows the drop without a notice.
        is ClientEvent.Error -> android.util.Log.w("buccanet", event.message)

        is ClientEvent.DeviceUnknown -> forgetDevice()

        else -> applyPeople(event)
    }
}

/** The person's contacts, invitations and devices; the events about messages were taken by the conversations. */
private suspend fun Session.applyPeople(event: ClientEvent) {
    when (event) {
        // The event carries the contacts alone; a block or unblock on another device changes the blocked too.
        is ClientEvent.ContactsUpdated -> {
            mutable.update { it.copy(contacts = event.contacts) }
            people.refreshBlocked()
        }

        is ClientEvent.Invited -> people.refreshInvitations()

        is ClientEvent.DevicesUpdated -> people.devicesChanged(event.devices)

        else -> Unit
    }
}

/** An event of a room, new or changed, sets or moves its reminder. */
private fun Session.remind(event: ClientEvent) {
    val message = when (event) {
        is ClientEvent.Message -> event.message
        is ClientEvent.MessageUpdated -> event.message
        is ClientEvent.Outgoing -> event.message
        else -> return
    }
    if (message.event != null) reminders.sync(message)
}

/** A room changed in place, as its draft or its members: it takes its new state without moving in the list. */
private fun Session.updated(room: RoomInfo) = mutable.update {
    it.copy(rooms = it.rooms.map { known -> if (known.roomId == room.roomId) room else known })
}
