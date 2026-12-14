package chat.buccanet.android.ui.rooms

import uniffi.buccanet_ffi.Invitation
import uniffi.buccanet_ffi.JoinPending
import uniffi.buccanet_ffi.PendingJoin
import uniffi.buccanet_ffi.RoomInfo

/** The key of the header above the people waiting to join a room. */
const val JOIN_REQUESTS_HEADER = "waiting-header"

/** The key of the header above the invitations. */
const val INVITATIONS_HEADER = "invitations-header"

/** The key of the row that opens the archive. */
const val ARCHIVE_ENTRY = "archive"

/** The key of the header above the rooms, shown when other sections lead the list. */
const val ROOMS_HEADER = "chats-header"

/** The key of the line a list with no room shows. */
const val NO_ROOMS = "empty"

/** The key of the row of a room this device asked to join, apart from the requests of other people. */
fun joiningKey(request: JoinPending): String = "joining-${request.requestId}"

/**
 * What waits above the rooms, top to bottom: devices waiting to be let in, people waiting to join a room this device
 * administers, invitations, then the rooms this device asked to join.
 */
class RowsAbove(
    val waitingDevices: List<PendingJoin> = emptyList(),
    val joins: List<PendingJoin> = emptyList(),
    val invitations: List<Invitation> = emptyList(),
    val joining: List<JoinPending> = emptyList(),
) {
    val any: Boolean
        get() = waitingDevices.isNotEmpty() || joins.isNotEmpty() || invitations.isNotEmpty() || joining.isNotEmpty()

    /** The key of the first of these rows, or null when none waits. */
    val topKey: Any?
        get() = waitingDevices.firstOrNull()?.requestId
            ?: JOIN_REQUESTS_HEADER.takeIf { joins.isNotEmpty() }
            ?: INVITATIONS_HEADER.takeIf { invitations.isNotEmpty() }
            ?: joining.firstOrNull()?.let(::joiningKey)
}

/**
 * What the room list shows: the rows [above], the archive's entry, then the rooms. [archived] holds the archived rooms
 * only when the filter shows the archive's entry.
 */
class RoomRowsContent(val above: RowsAbove, val archived: List<RoomInfo>, val rooms: List<RoomInfo>) {
    /** The key of the row that leads the list, so a list read from its top stays there when a row arrives above. */
    val topKey: Any
        get() = above.topKey
            ?: ARCHIVE_ENTRY.takeIf { archived.isNotEmpty() }
            ?: rooms.firstOrNull()?.roomId
            ?: NO_ROOMS
}
