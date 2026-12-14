package chat.buccanet.android.ui.rooms

import uniffi.buccanet_ffi.Invitation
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

/**
 * What the room list shows, top to bottom: devices waiting to be let in, people waiting to join, invitations, the
 * archive's entry, then the rooms. [archived] holds the archived rooms only when the filter shows the archive's entry.
 */
class RoomRowsContent(
    val waitingDevices: List<PendingJoin>,
    val joins: List<PendingJoin>,
    val invitations: List<Invitation>,
    val archived: List<RoomInfo>,
    val rooms: List<RoomInfo>,
) {
    /** True when rows other than rooms lead the list, which then names its rooms under a header. */
    val sections: Boolean get() = waitingDevices.isNotEmpty() || joins.isNotEmpty() || invitations.isNotEmpty()

    /** The key of the row that leads the list, so a list read from its top stays there when a row arrives above. */
    val topKey: Any
        get() = waitingDevices.firstOrNull()?.requestId
            ?: JOIN_REQUESTS_HEADER.takeIf { joins.isNotEmpty() }
            ?: INVITATIONS_HEADER.takeIf { invitations.isNotEmpty() }
            ?: ARCHIVE_ENTRY.takeIf { archived.isNotEmpty() }
            ?: rooms.firstOrNull()?.roomId
            ?: NO_ROOMS
}
