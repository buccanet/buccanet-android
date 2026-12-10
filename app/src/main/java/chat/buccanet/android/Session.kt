package chat.buccanet.android

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uniffi.buccanet_ffi.Activity
import uniffi.buccanet_ffi.BuccanetClient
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
const val FORGOTTEN =
    "The relay no longer knows this device. Its keys are set aside on this phone, and you can create a new device."

private const val DEVICE_UNKNOWN = "device_unknown"

/** Only the relay's device_unknown means the device is gone; any other failure keeps it. */
private fun Throwable.isDeviceUnknown() = failureCode() == DEVICE_UNKNOWN

data class SessionState(
    val status: Status = Status.LOADING,
    val myName: String = "",
    val myDeviceId: String = "",
    /** The id of this device's profile photo, if it has one. */
    val ownPhoto: String? = null,
    val rooms: List<RoomInfo> = emptyList(),
    val messages: Map<String, List<ChatMessage>> = emptyMap(),
    /** Presence, typing and read positions of each room's members, by room. */
    val activity: Map<String, List<Activity>> = emptyMap(),
    val pending: List<PendingJoin> = emptyList(),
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
    val live: Boolean = false,
    val notice: String? = null,
    /** A room a notification asked to show, waiting for the chats screen. */
    val requestedRoom: String? = null,
    /** True when a notification about a waiting device asked for the Devices tab. */
    val requestedDevices: Boolean = false,
)

/** A member's newest activity replaces the one it had in its room. */
private fun Map<String, List<Activity>>.with(roomId: String, activity: Activity): Map<String, List<Activity>> =
    this + (roomId to (this[roomId].orEmpty().filterNot { it.deviceId == activity.deviceId } + activity))

/** A notification about a device waiting in the person's devices room asks for the Devices tab. */
private fun SessionState.resolved(): SessionState {
    val wanted = requestedRoom ?: return this
    val device = rooms.none { it.roomId == wanted } && pending.any { it.roomId == wanted && it.code != null }
    return if (device) copy(requestedRoom = null, requestedDevices = true) else this
}

/**
 * One Buccanet device for the app: owns the Rust client and mirrors its state for Compose. Rooms
 * and messages live here; the person's contacts, invitations and devices in [People].
 */
class Session(private val store: SecureStore, private val relayUrl: String, internal val alerts: Alerts) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    internal val mutable = MutableStateFlow(SessionState())
    val state: StateFlow<SessionState> = mutable
    internal var client: BuccanetClient? = null
        private set
    /** The host of the current device; a forgotten device's host saves nothing more. */
    private var host: Host? = null
    /** The current device's run loop, which follows its rooms until the device is deleted. */
    private var runLoop: Job? = null
    val people = People(this)
    val photos = Photos(this)
    val push = Push(this)
    /** The device's startup, begun once per process by the screen or by a push, whichever comes first. */
    private var booting: Job? = null
    /** True while the app is in front; a message for the room on screen then needs no notification. */
    @Volatile
    var foreground = false
        set(value) {
            field = value
            clearSeenRoom()
        }

    /** The conversation on screen, if any. */
    @Volatile
    var onScreen: String? = null
        set(value) {
            field = value
            clearSeenRoom()
        }

    /** The room the person sees has nothing left to announce: its message notifications go. */
    private fun clearSeenRoom() {
        val room = onScreen ?: return
        if (foreground) alerts.clearRoom(room)
    }

    /** Calls into the Rust core always run on the IO pool, so their resumptions never run inline on a Rust thread. */
    internal suspend fun <T> core(block: suspend () -> T): T = withContext(Dispatchers.IO) { block() }

    /** Starts the device once per process: two clients over one stored state would each overwrite the other. */
    @Synchronized
    fun ensureStarted(): Job = booting ?: boot().also { booting = it }

    /** Starts again after a startup that failed, which left no client behind. */
    @Synchronized
    fun retry(): Job = boot().also { booting = it }

    /**
     * A push woke the app. The device starts if this process had not, then catches up once, and what the sync
     * brings raises its notifications.
     */
    suspend fun wake() {
        ensureStarted().join()
        val instance = client ?: return
        runCatching { core { instance.sync() } }.onFailure { android.util.Log.w("buccanet", "the woken sync failed", it) }
    }

    private fun boot() = scope.launch {
        mutable.update { it.copy(status = Status.LOADING) }
        val stored = store.load()
        if (stored == null) {
            mutable.update { it.copy(status = Status.NEEDS_DEVICE) }
            return@launch
        }
        runCatching { core { BuccanetClient.restore(stored, newHost()) } }
            .onSuccess { begin(it) }
            .onFailure { error -> failed(error) }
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
            if (error.isDeviceUnknown()) forgetDevice() else failed(error)
        }
    }

    /** The device could not start; the failed screen words the reason from its code. */
    private fun failed(error: Throwable) =
        mutable.update { it.copy(status = Status.FAILED, notice = failureText(error)) }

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
        // The rooms load first, so a notification the sync raises names its room, as one a push woke for does.
        refreshRooms()
        core { instance.sync() }
        refreshRooms()
        loadAll(instance)
        people.refresh()
        photos.refreshOwn()
        runLoop = scope.launch(Dispatchers.IO) { instance.run() }
        push.register()
    }

    /**
     * Deletes this device: the core leaves every room and has the relay delete what it holds for the device. Once
     * it returns, the run loop stops, the phone erases the device's state and key, and onboarding shows.
     */
    suspend fun deleteThisDevice() {
        val instance = client ?: return
        core { instance.deleteThisDevice() }
        host?.retired = true
        runLoop?.cancel()
        client = null
        core { store.erase() }
        alerts.clearAll()
        mutable.value = SessionState(status = Status.NEEDS_DEVICE)
    }

    /**
     * Reads every room's messages and the join requests of every room this device administers,
     * the person's devices room included, all at once: a slow network costs one round trip.
     */
    private suspend fun loadAll(instance: BuccanetClient) = coroutineScope {
        val roomIds = state.value.rooms.map { it.roomId }
        val adminRooms = core { instance.rooms() }.filter { it.admin }.map { it.roomId }
        val history = roomIds.map { id ->
            async { id to runCatching { core { instance.messages(id, 0UL) } }.getOrDefault(emptyList()) }
        }
        val requests = adminRooms.map { id ->
            async { runCatching { core { instance.pendingRequests(id) } }.getOrDefault(emptyList()) }
        }
        val activity = roomIds.associateWith { id -> core { instance.activity(id) } }
        val loaded = history.awaitAll().toMap()
        val waiting = requests.awaitAll().flatten()
        mutable.update { it.copy(messages = it.messages + loaded, activity = activity, pending = waiting).resolved() }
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

    /** Marks the room read up to its newest message while it is on screen; a failure only costs the unread count. */
    suspend fun markRead(roomId: String) {
        val instance = client ?: return
        val current = state.value
        val room = current.rooms.firstOrNull { it.roomId == roomId } ?: return
        val newest = current.messages[roomId]?.lastOrNull()?.seq ?: return
        if (room.unread == 0u && room.readSeq >= newest) return
        runCatching { core { instance.markRead(roomId, newest) } }
            .onSuccess { read ->
                mutable.update { it.copy(rooms = it.rooms.map { r -> if (r.roomId == roomId) read else r }) }
            }
            .onFailure { android.util.Log.w("buccanet", "marking read failed", it) }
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
        core {
            if (approve) {
                instance.approve(request.roomId, request.requestId)
            } else {
                instance.reject(request.roomId, request.requestId)
            }
        }
        closeJoin(request.requestId)
        refreshRooms()
    }

    /** A join request no longer waits: its card and its notification go. */
    private fun closeJoin(requestId: String) {
        mutable.update { it.copy(pending = it.pending.filterNot { p -> p.requestId == requestId }) }
        alerts.clear(requestId)
    }

    fun dismissNotice() = mutable.update { it.copy(notice = null) }

    /** Hides a join request's card; the members sheet keeps listing it. */
    fun dismissJoin(requestId: String) = mutable.update { it.copy(dismissedJoins = it.dismissedJoins + requestId) }

    fun notify(notice: String) = mutable.update { it.copy(notice = notice) }

    /** Tells the person an action failed, in words chosen from the failure's code. */
    fun fail(error: Throwable) {
        android.util.Log.w("buccanet", "action failed", error)
        notify(failureText(error))
    }

    /** Keeps a link the app was opened with until the screen that takes it shows. */
    fun open(link: String) = mutable.update { it.copy(openedLink = link) }

    fun linkTaken() = mutable.update { it.copy(openedLink = null) }

    /** Shows the room a notification named, once the rooms are loaded when the app starts from it. */
    fun show(roomId: String) = mutable.update { it.copy(requestedRoom = roomId).resolved() }

    fun requestTaken() = mutable.update { it.copy(requestedRoom = null, requestedDevices = false) }

    private suspend fun apply(event: ClientEvent) {
        announce(event)
        when (event) {
            is ClientEvent.Message -> took(event.message)
            is ClientEvent.JoinRequested -> mutable.update {
                it.copy(pending = it.pending.filterNot { p -> p.requestId == event.request.requestId } + event.request)
            }
            // A room update also brings profiles and photos. Profiles name the person's devices, and
            // a photo set on another of them becomes this device's photo.
            is ClientEvent.JoinedRoom, is ClientEvent.RoomUpdated, is ClientEvent.LeftRoom -> {
                refreshRooms()
                people.refreshDevices()
                photos.refreshOwn()
            }
            is ClientEvent.HistoryImported -> {
                refreshMessages(event.roomId)
                val noun = if (event.count == 1u) "message" else "messages"
                mutable.update { it.copy(notice = "${event.sharedBy} shared ${event.count} earlier $noun.") }
            }
            is ClientEvent.JoinRejected -> mutable.update { it.copy(notice = "Your request to join was declined.") }
            is ClientEvent.JoinClosed -> closeJoin(event.requestId)
            is ClientEvent.Connection -> mutable.update { it.copy(live = event.live) }
            // The event carries the contacts alone; a block or unblock on another device changes the blocked too.
            is ClientEvent.ContactsUpdated -> {
                mutable.update { it.copy(contacts = event.contacts) }
                people.refreshBlocked()
            }
            is ClientEvent.Invited -> people.refreshInvitations()
            is ClientEvent.DevicesUpdated -> people.devicesChanged(event.devices)
            is ClientEvent.Activity ->
                mutable.update { it.copy(activity = it.activity.with(event.roomId, event.activity)) }
            // The run loop reconnects by itself. The live state shows the drop without a notice.
            is ClientEvent.Error -> android.util.Log.w("buccanet", event.message)
            is ClientEvent.DeviceUnknown -> forgetDevice()
        }
    }

    /** A message joins its room's list once, in seq order, and the room list follows it. */
    private suspend fun took(message: ChatMessage) {
        mutable.update {
            val list = it.messages[message.roomId].orEmpty()
            if (list.any { m -> m.seq == message.seq }) it
            else it.copy(messages = it.messages + (message.roomId to (list + message).sortedBy { m -> m.seq }))
        }
        refreshRooms()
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
