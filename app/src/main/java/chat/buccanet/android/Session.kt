package chat.buccanet.android

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uniffi.buccanet_ffi.BuccanetClient
import uniffi.buccanet_ffi.BuccanetException
import uniffi.buccanet_ffi.BuccanetHost
import uniffi.buccanet_ffi.ChatMessage
import uniffi.buccanet_ffi.ClientEvent
import uniffi.buccanet_ffi.Contact
import uniffi.buccanet_ffi.DeviceInfo
import uniffi.buccanet_ffi.DeviceKind
import uniffi.buccanet_ffi.Invitation
import uniffi.buccanet_ffi.PendingJoin
import uniffi.buccanet_ffi.RoomInfo
import uniffi.buccanet_ffi.defaultRoomPolicy

enum class Status { LOADING, NEEDS_DEVICE, READY, FAILED }

/** What onboarding says after the relay forgot this phone's device, as after a relay reset. */
const val FORGOTTEN = "The relay no longer knows this device. Its keys are set aside on this phone, and you can create a new device."

private const val DEVICE_UNKNOWN = "device_unknown"

/** Only the relay's device_unknown means the device is gone; any other failure keeps it. */
private fun Throwable.isDeviceUnknown() = (this as? BuccanetException.Failed)?.code == DEVICE_UNKNOWN

data class SessionState(
    val status: Status = Status.LOADING,
    val myName: String = "",
    val myDeviceId: String = "",
    val rooms: List<RoomInfo> = emptyList(),
    val messages: Map<String, List<ChatMessage>> = emptyMap(),
    val pending: List<PendingJoin> = emptyList(),
    val contacts: List<Contact> = emptyList(),
    val invitations: List<Invitation> = emptyList(),
    /** This person's devices. */
    val devices: List<DeviceInfo> = emptyList(),
    /** A contact, device or invite link the app was opened with, waiting for the screen that takes it. */
    val openedLink: String? = null,
    val live: Boolean = false,
    val notice: String? = null,
)

/**
 * One Buccanet device for the app: owns the Rust client and mirrors its state for Compose. Rooms
 * and messages live here; the person's contacts, invitations and devices in [People].
 */
class Session(private val store: SecureStore, private val relayUrl: String) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    internal val mutable = MutableStateFlow(SessionState())
    val state: StateFlow<SessionState> = mutable
    internal var client: BuccanetClient? = null
        private set
    /** The host of the current device; a forgotten device's host saves nothing more. */
    private var host: Host? = null
    val people = People(this)

    /** Calls into the Rust core always run on the IO pool, so their resumptions never run inline on a Rust thread. */
    internal suspend fun <T> core(block: suspend () -> T): T = withContext(Dispatchers.IO) { block() }

    fun boot() = scope.launch {
        val stored = store.load()
        if (stored == null) {
            mutable.update { it.copy(status = Status.NEEDS_DEVICE) }
            return@launch
        }
        runCatching { core { BuccanetClient.restore(stored, newHost()) } }
            .onSuccess { begin(it) }
            .onFailure { error -> mutable.update { it.copy(status = Status.FAILED, notice = error.message) } }
    }

    /** Registers the device; a failure stays with the caller, the onboarding screen. */
    suspend fun createDevice(name: String) {
        val instance = core { BuccanetClient.register(relayUrl, name, DeviceKind.HUMAN, newHost()) }
        mutable.update { it.copy(notice = null) }
        // The device lives as long as the app, so its startup runs in the session's scope: the
        // onboarding screen leaves as soon as the device is ready, and its scope ends with it.
        scope.launch { begin(instance) }
    }

    private suspend fun begin(instance: BuccanetClient) {
        runCatching { start(instance) }.onFailure { error ->
            android.util.Log.w("buccanet", "device startup failed", error)
            if (error.isDeviceUnknown()) forgetDevice()
            else mutable.update { it.copy(status = Status.FAILED, notice = error.message) }
        }
    }

    private fun newHost() = Host().also { host = it }

    /** Sets aside a device the relay no longer knows, at start or while it runs, and offers a new one. */
    private suspend fun forgetDevice() {
        host?.retired = true
        client = null
        core { store.archive() }
        mutable.value = SessionState(status = Status.NEEDS_DEVICE, notice = FORGOTTEN)
    }

    private suspend fun start(instance: BuccanetClient) {
        client = instance
        mutable.update { it.copy(status = Status.READY, myName = instance.name(), myDeviceId = instance.deviceId()) }
        core { instance.sync() }
        refreshRooms()
        state.value.rooms.forEach { room -> refreshMessages(room.roomId) }
        loadPending(instance)
        people.refresh()
        scope.launch(Dispatchers.IO) { instance.run() }
    }

    /** Join requests in every room this device administers, the person's devices room included. */
    private suspend fun loadPending(instance: BuccanetClient) {
        for (room in core { instance.rooms() }.filter { it.admin }) {
            val waiting = runCatching { core { instance.pendingRequests(room.roomId) } }.getOrDefault(emptyList())
            mutable.update { it.copy(pending = it.pending.filterNot { p -> p.roomId == room.roomId } + waiting) }
        }
    }

    suspend fun refreshRooms() {
        val instance = client ?: return
        // The person's devices room is no conversation, so it stays out of the list.
        val rooms = core { instance.rooms() }.filterNot { room -> room.devices }
        mutable.update { it.copy(rooms = rooms.sortedByDescending { room -> room.lastSeq }) }
    }

    suspend fun refreshMessages(roomId: String) {
        val instance = client ?: return
        val list = core { instance.messages(roomId, 0UL) }
        mutable.update { it.copy(messages = it.messages + (roomId to list)) }
    }

    suspend fun send(roomId: String, text: String) {
        val instance = client ?: return
        core { instance.sendText(roomId, text) }
        refreshMessages(roomId)
    }

    suspend fun createRoom(title: String, approval: Boolean, maxMembers: UInt): RoomInfo? {
        val policy = core { defaultRoomPolicy() }.copy(approval = approval, maxMembers = maxMembers)
        val instance = client ?: return null
        val room = core { instance.createRoom(title.ifBlank { null }, policy) }
        refreshRooms()
        return room
    }

    suspend fun invite(roomId: String): String {
        val instance = client ?: return ""
        return core { instance.createInvite(roomId) }
    }

    suspend fun join(link: String) {
        val instance = client ?: return
        core { instance.join(link) }
        mutable.update { it.copy(notice = "Join requested. The room appears once an admin lets you in.") }
    }

    suspend fun decide(request: PendingJoin, approve: Boolean) {
        val instance = client ?: return
        core { if (approve) instance.approve(request.roomId, request.requestId) else instance.reject(request.roomId, request.requestId) }
        mutable.update { it.copy(pending = it.pending.filterNot { p -> p.requestId == request.requestId }) }
        refreshRooms()
    }

    fun dismissNotice() = mutable.update { it.copy(notice = null) }

    fun notify(notice: String) = mutable.update { it.copy(notice = notice) }

    /** Keeps a link the app was opened with until the screen that takes it shows. */
    fun open(link: String) = mutable.update { it.copy(openedLink = link) }

    fun linkTaken() = mutable.update { it.copy(openedLink = null) }

    private suspend fun apply(event: ClientEvent) {
        when (event) {
            is ClientEvent.Message -> {
                val message = event.message
                mutable.update {
                    val list = it.messages[message.roomId].orEmpty()
                    if (list.any { m -> m.seq == message.seq }) it
                    else it.copy(messages = it.messages + (message.roomId to (list + message).sortedBy { m -> m.seq }))
                }
                refreshRooms()
            }
            is ClientEvent.JoinRequested -> mutable.update {
                it.copy(pending = it.pending.filterNot { p -> p.requestId == event.request.requestId } + event.request)
            }
            // A room update also brings profiles, which name the person's devices.
            is ClientEvent.JoinedRoom, is ClientEvent.RoomUpdated, is ClientEvent.LeftRoom -> {
                refreshRooms()
                people.refreshDevices()
            }
            is ClientEvent.HistoryImported -> {
                refreshMessages(event.roomId)
                val noun = if (event.count == 1u) "message" else "messages"
                mutable.update { it.copy(notice = "${event.sharedBy} shared ${event.count} earlier $noun.") }
            }
            is ClientEvent.JoinRejected -> mutable.update { it.copy(notice = "Your request to join was declined.") }
            is ClientEvent.Connection -> mutable.update { it.copy(live = event.live) }
            is ClientEvent.ContactsUpdated -> mutable.update { it.copy(contacts = event.contacts) }
            is ClientEvent.Invited -> people.refreshInvitations()
            is ClientEvent.DevicesUpdated -> people.devicesChanged(event.devices)
            // Presence and typing have no screen in this app yet.
            is ClientEvent.Activity -> Unit
            is ClientEvent.Error -> android.util.Log.w("buccanet", event.message)
            is ClientEvent.DeviceUnknown -> forgetDevice()
        }
    }

    /** SDK callbacks arrive on Rust threads; state changes go back to the main dispatcher. */
    private inner class Host : BuccanetHost {
        @Volatile
        var retired = false

        override fun onEvent(event: ClientEvent) {
            if (!retired) scope.launch { apply(event) }
        }

        override fun saveState(state: ByteArray) {
            if (!retired) store.save(state)
        }
    }
}
