package chat.buccanet.android

import uniffi.buccanet_ffi.RoomPreview
import android.content.Context
import androidx.annotation.StringRes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uniffi.buccanet_ffi.Activity
import uniffi.buccanet_ffi.BuccanetClient
import uniffi.buccanet_ffi.BuccanetHost
import uniffi.buccanet_ffi.ChatList
import uniffi.buccanet_ffi.ClientEvent
import uniffi.buccanet_ffi.Contact
import uniffi.buccanet_ffi.DeviceInfo
import uniffi.buccanet_ffi.DeviceKind
import uniffi.buccanet_ffi.Invitation
import uniffi.buccanet_ffi.PendingJoin
import uniffi.buccanet_ffi.RoomInfo
import chat.buccanet.android.media.VoiceDrafts
import chat.buccanet.android.media.VoicePlayer

enum class Status { LOADING, NEEDS_DEVICE, READY, FAILED }

private const val DEVICE_UNKNOWN = "device_unknown"

/** The folder of filesDir that holds attachments and the older pages of each room's history. */
private const val MEDIA_DIR = "media"

/** Only the relay's device_unknown means the device is gone; any other failure keeps it. */
private fun Throwable.isDeviceUnknown() = failureCode() == DEVICE_UNKNOWN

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
    /** A message to bring into view once its room shows, as a starred message or a search result asks. */
    val requestedMessage: RequestedMessage? = null,
    /** The lists of rooms the person made, such as Work or Family. */
    val lists: List<ChatList> = emptyList(),
    /** Archived rooms stay in the archive when a message arrives. */
    val keepArchived: Boolean = false,
)

/** A notification about a device waiting in the person's devices room asks for the Devices tab. */
private fun SessionState.resolved(): SessionState {
    val wanted = requestedRoom ?: return this
    val device = rooms.none { it.roomId == wanted } && pending.any { it.roomId == wanted && it.code != null }
    return if (device) copy(requestedRoom = null, requestedDevices = true) else this
}

/**
 * One Buccanet device for the app: owns the Rust client and mirrors its state for Compose. The rooms live here, the
 * open conversation in [Conversations], and the person's contacts, invitations and devices in [People]. [context] is
 * the application's, for the words of notices.
 */
class Session(
    internal val context: Context,
    private val store: SecureStore,
    private val relayUrl: String,
    internal val alerts: Alerts,
) {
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
    val conversations = Conversations(this)
    val changes = MessageChanges(this)
    val organizer = Organizer(this)
    val media = MediaFiles(this)
    val gatherings = Gatherings(this)
    val reminders = Reminders(context)
    val voiceDrafts = VoiceDrafts(context)

    /** The one voice player of the app, which keeps playing outside the room it started in. */
    val voice = VoicePlayer(context)
    val connectivity = Connectivity(context)

    /** Asks for the room list again; a burst of messages folds into one reading of it. */
    private val roomsWanted = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    init {
        scope.launch { roomsWanted.collect { refreshRooms() } }
        scope.launch { conversations.runQueue() }
    }

    /** The device's startup, begun once per process by the screen or by a push, whichever comes first. */
    private var booting: Job? = null

    /** True while the app is in front; a message for the room on screen then needs no notification. */
    @Volatile
    var foreground = false
        set(value) {
            field = value
            clearSeenRoom()
            if (!value) organizer.relock()
            client?.let { instance -> scope.launch { runCatching { core { instance.setAway(!value) } } } }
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

    /** Runs work that outlives the screen that starts it, such as keeping a draft as its room closes. */
    internal fun launch(block: suspend () -> Unit) = scope.launch { block() }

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
        runCatching { core { instance.sync() } }
            .onFailure { android.util.Log.w("buccanet", "the woken sync failed", it) }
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
        mutable.update { it.copy(status = Status.FAILED, notice = context.getString(failureText(error))) }

    private fun newHost() = Host().also { host = it }

    /** Sets aside a device the relay no longer knows, at start or while it runs, and offers a new one. */
    internal suspend fun forgetDevice() {
        host?.retired = true
        client = null
        core { store.archive() }
        mutable.value = SessionState(status = Status.NEEDS_DEVICE, notice = context.getString(R.string.app_forgotten))
    }

    /**
     * Shows what the phone holds at once, then catches up with the relay. Offline, the sync fails and the app stays
     * on its saved state; the run loop connects once the relay is in reach and brings what came meanwhile.
     */
    private suspend fun start(instance: BuccanetClient) {
        client = instance
        // The bytes of attachments and older pages of history live in the app's own folder, set before anything runs.
        val media = java.io.File(context.filesDir, MEDIA_DIR).apply { mkdirs() }
        core { instance.setMediaDir(media.path) }
        mutable.update { it.copy(status = Status.READY, myName = instance.name(), myDeviceId = instance.deviceId()) }
        // The rooms load first, so a notification the sync raises names its room, as one a push woke for does.
        refreshRooms()
        runCatching { core { instance.setAway(!foreground) } }
        runCatching { core { instance.sync() } }.onFailure { error ->
            if (error.isDeviceUnknown()) throw error
            android.util.Log.w("buccanet", "the first sync waits for the relay", error)
        }
        refreshRooms()
        loadAll(instance)
        runCatching { people.refresh() }.onFailure { android.util.Log.w("buccanet", "people wait for the relay", it) }
        photos.refreshOwn()
        organizer.load()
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
        voice.stop()
        core {
            store.erase()
            java.io.File(context.filesDir, MEDIA_DIR).deleteRecursively()
        }
        alerts.clearAll()
        mutable.value = SessionState(status = Status.NEEDS_DEVICE)
    }

    /**
     * Reads the members' activity of every room and the join requests of every room this device administers, the
     * person's devices room included, all at once: a slow network costs one round trip. History stays on the phone
     * until a room opens.
     */
    private suspend fun loadAll(instance: BuccanetClient) = coroutineScope {
        val roomIds = state.value.rooms.map { it.roomId }
        val adminRooms = core { instance.rooms() }.filter { it.admin }.map { it.roomId }
        val requests = adminRooms.map { id ->
            async { runCatching { core { instance.pendingRequests(id) } }.getOrDefault(emptyList()) }
        }
        val activity = roomIds.associateWith { id -> core { instance.activity(id) } }
        val waiting = requests.awaitAll().flatten()
        mutable.update { it.copy(activity = activity, pending = waiting).resolved() }
    }

    /** Reads the room list as the core orders it, the most recently active first. */
    suspend fun refreshRooms() {
        val instance = client ?: return
        // The person's devices room is no conversation, so it stays out of the list.
        val rooms = core { instance.rooms() }.filterNot { room -> room.devices }
        mutable.update { it.copy(rooms = rooms) }
    }

    /** A room's preview or order may have moved; the list is read again once the current burst of events passed. */
    internal fun roomsChanged() {
        roomsWanted.tryEmit(Unit)
    }

    /** Marks the room read up to its newest message while it is on screen; a failure only costs the unread count. */
    suspend fun markRead(roomId: String) {
        val instance = client ?: return
        val room = state.value.rooms.firstOrNull { it.roomId == roomId } ?: return
        val newest = room.lastSeq
        if (newest == 0UL || (room.unread == 0u && room.readSeq >= newest)) return
        room.firstUnreadMention?.let { conversations.keepMention(roomId, it) }
        runCatching { core { instance.markRead(roomId, newest) } }
            .onSuccess { read ->
                mutable.update { it.copy(rooms = it.rooms.map { r -> if (r.roomId == roomId) read else r }) }
            }
            .onFailure { android.util.Log.w("buccanet", "marking read failed", it) }
    }

    suspend fun invite(roomId: String): String {
        val instance = client ?: return ""
        return core { instance.createInvite(roomId) }
    }

    /** The room an invite link opens, read before joining: its name from the link, its members, its approval. */
    suspend fun previewInvite(link: String): RoomPreview {
        val instance = checkNotNull(client) { "no device to read the invite with" }
        return core { instance.previewInvite(link) }
    }

    suspend fun join(link: String) {
        val instance = client ?: return
        runCatching { core { instance.join(link) } }
            .onFailure { android.util.Log.w("buccanet", "joining from a link failed", it) }
            .getOrThrow()
        notify(R.string.app_join_requested)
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
    internal fun closeJoin(requestId: String) {
        mutable.update { it.copy(pending = it.pending.filterNot { p -> p.requestId == requestId }) }
        alerts.clear(requestId)
    }

    fun dismissNotice() = mutable.update { it.copy(notice = null) }

    /** The person copied or closed the texts a room this device is no longer in left unsent. */
    fun unsentTaken() = mutable.update { it.copy(unsent = null) }

    internal fun leftUnsent(unsent: Unsent) = mutable.update { it.copy(unsent = unsent) }

    /** Hides a join request's card; the members sheet keeps listing it. */
    fun dismissJoin(requestId: String) = mutable.update { it.copy(dismissedJoins = it.dismissedJoins + requestId) }

    fun notify(notice: String) = mutable.update { it.copy(notice = notice) }

    internal fun notify(@StringRes words: Int, vararg args: Any) = notify(context.getString(words, *args))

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

    /** Opens a room at one of its messages. */
    fun show(roomId: String, messageId: String) =
        mutable.update { it.copy(requestedRoom = roomId, requestedMessage = RequestedMessage(roomId, messageId)) }

    /** The room on screen took the message it was asked to show. */
    fun messageTaken() = mutable.update { it.copy(requestedMessage = null) }

    fun requestTaken() = mutable.update { it.copy(requestedRoom = null, requestedDevices = false) }

    /** SDK callbacks arrive on Rust threads; state changes go back to the main dispatcher. */
    private inner class Host : BuccanetHost {
        @Volatile
        var retired = false

        override fun onEvent(event: ClientEvent) {
            if (!retired) scope.launch { apply(event) }
        }

        override fun saveState(state: ByteArray) {
            if (!retired) traced("Buccanet save") { store.save(state) }
        }
    }
}
