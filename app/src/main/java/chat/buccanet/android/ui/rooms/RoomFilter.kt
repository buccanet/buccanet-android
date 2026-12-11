package chat.buccanet.android.ui.rooms

import uniffi.buccanet_ffi.RoomInfo

/** What the room list shows: every room, the unread ones, the groups, or one of the person's lists. */
sealed interface RoomFilter {
    data object All : RoomFilter
    data object Unread : RoomFilter
    data object Groups : RoomFilter
    data class InList(val listId: String) : RoomFilter
}

/** A room waits for the person: messages it has not read, or the reminder of Mark as unread. */
val RoomInfo.waiting: Boolean get() = unread > 0u || markedUnread

/**
 * The rooms a filter keeps, in the core's order, from what the phone already holds. Archived rooms stay out of every
 * filter; the archive lists them.
 */
fun List<RoomInfo>.filtered(filter: RoomFilter): List<RoomInfo> = filter { room ->
    !room.archived && when (filter) {
        RoomFilter.All -> true
        RoomFilter.Unread -> room.waiting
        RoomFilter.Groups -> room.peer == null
        is RoomFilter.InList -> filter.listId in room.lists
    }
}

/** The archived rooms, in the core's order. */
fun List<RoomInfo>.archive(): List<RoomInfo> = filter { it.archived }
