package chat.buccanet.android

import uniffi.buccanet_ffi.Activity
import uniffi.buccanet_ffi.ChatList
import uniffi.buccanet_ffi.Contact
import uniffi.buccanet_ffi.DeviceInfo
import uniffi.buccanet_ffi.Invitation
import uniffi.buccanet_ffi.JoinPending
import uniffi.buccanet_ffi.PendingJoin
import uniffi.buccanet_ffi.RoomInfo

enum class Status { LOADING, NEEDS_DEVICE, READY, FAILED }

/** A message to bring into view, with its room, so only that room's screen takes it. */
data class RequestedMessage(val roomId: String, val messageId: String)

/** What a room this device is no longer in left unsent: its name, and the queued texts and the draft. */
data class Unsent(val title: String?, val texts: List<String>)

data class SessionState(
    val status: Status = Status.LOADING,
    val myName: String = "",
    val myDeviceId: String = "",
    /** The id of this device's profile photo, if it has one. */
    val ownPhoto: String? = null,
    /** The rooms, most recently active first, as the core orders them. */
    val rooms: List<RoomInfo> = emptyList(),
    /** Presence, typing and read positions of each room's members, by room. */
    val activity: Map<String, List<Activity>> = emptyMap(),
    val pending: List<PendingJoin> = emptyList(),
    /** The join requests this device sent that still wait for an admin, read from the core so they outlive a restart. */
    val waitingJoins: List<JoinPending> = emptyList(),
    /** Join requests whose card the person closed; they stay hidden until the app restarts. */
    val dismissedJoins: Set<String> = emptySet(),
    val contacts: List<Contact> = emptyList(),
    /** The persons blocked, contacts before or not; `contacts` leaves them out. */
    val blocked: List<Contact> = emptyList(),
    val invitations: List<Invitation> = emptyList(),
    /** This person's devices. */
    val devices: List<DeviceInfo> = emptyList(),
    /** A contact, device or invite link the app was opened with, waiting for the screen that takes it. */
    val openedLink: String? = null,
    /** True while the device's stream to the relay is open. */
    val live: Boolean = false,
    val notice: String? = null,
    /** The texts never sent in a room this device left or lost, and its draft, waiting for the person to copy them. */
    val unsent: Unsent? = null,
    /** A room a notification asked to show, waiting for the chats screen. */
    val requestedRoom: String? = null,
    /** True when a notification about a waiting device asked for the Devices tab. */
    val requestedDevices: Boolean = false,
    /** True when the person tapped their own face in a room, which opens their profile. */
    val requestedProfile: Boolean = false,
    /** A message to bring into view once its room shows, as a starred message or a search result asks. */
    val requestedMessage: RequestedMessage? = null,
    /** The lists of rooms the person made, such as Work or Family. */
    val lists: List<ChatList> = emptyList(),
    /** Archived rooms stay in the archive when a message arrives. */
    val keepArchived: Boolean = false,
)

/** A notification about a device waiting in the person's devices room asks for the Devices tab. */
internal fun SessionState.resolved(): SessionState {
    val wanted = requestedRoom ?: return this
    val device = rooms.none { it.roomId == wanted } && pending.any { it.roomId == wanted && it.code != null }
    return if (device) copy(requestedRoom = null, requestedDevices = true) else this
}

/**
 * Takes the rooms this device holds and the join requests it still waits on, as the core lists them. The person's
 * devices room is no conversation, so it stays out of the list while its requests stay; the join requests of a room no
 * longer held, left, deleted or removed from, go with it, and a request whose room arrived stops waiting.
 */
fun SessionState.withRooms(held: List<RoomInfo>, waiting: List<JoinPending>): SessionState {
    val heldIds = held.map { it.roomId }.toSet()
    return copy(
        rooms = held.filterNot { it.devices },
        pending = pending.filter { it.roomId in heldIds },
        waitingJoins = waiting.filterNot { it.roomId in heldIds },
    )
}
