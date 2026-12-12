package chat.buccanet.android

import com.google.android.gms.tasks.Task
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.suspendCancellableCoroutine
import uniffi.buccanet_ffi.NotificationDefaults
import uniffi.buccanet_ffi.NotificationLevel
import uniffi.buccanet_ffi.Platform
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Push and the person's notification choices. Firebase addresses this install by its installation
 * ID; the core seals it into the wake handles it leaves with the relay, so a closed app wakes when
 * something arrives. A phone without Play services gets no ID and keeps the notifications it raises
 * while it runs.
 */
class Push internal constructor(private val session: Session) {
    /** Registers with Firebase, which then hands the installation ID to [BuccanetMessagingService.onRegistered]. */
    suspend fun register() {
        runCatching { FirebaseMessaging.getInstance().register().awaitResult() }
            .onFailure { android.util.Log.w("buccanet", "no push registration", it) }
    }

    /** Firebase registered this install, or changed its ID; the core seals its handles again when it changed. */
    suspend fun registered(token: String) {
        val instance = session.client ?: return
        runCatching { session.core { instance.setPushToken(Platform.FCM, token) } }
            .onFailure { android.util.Log.w("buccanet", "the wake handles were not registered", it) }
    }

    suspend fun setRoomNotifications(roomId: String, level: NotificationLevel) {
        val instance = session.client ?: return
        session.core { instance.setRoomNotifications(roomId, level) }
    }

    /** How direct chats and groups notify unless a room has its own choice, and whether reactions notify. */
    suspend fun defaults(): NotificationDefaults? {
        val instance = session.client ?: return null
        return session.core { instance.notificationDefaults() }
    }

    suspend fun setDefaults(defaults: NotificationDefaults) {
        val instance = session.client ?: return
        session.core { instance.setNotificationDefaults(defaults) }
        session.refreshRooms()
    }

    /** Lets a room follow the default for its kind again. */
    suspend fun useDefault(roomId: String) {
        val instance = session.client ?: return
        session.core { instance.resetRoomNotifications(roomId) }
        session.refreshRooms()
    }

    /** Silences a member of a room, or hears it again, on all of the person's devices. */
    suspend fun setMemberSilenced(roomId: String, deviceId: String, silenced: Boolean) {
        val instance = session.client ?: return
        session.core { instance.setMemberSilenced(roomId, deviceId, silenced) }
    }
}

/** The result of a Play services task, without the coroutines adapter library. */
private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { continuation.resume(it) }
    addOnFailureListener { continuation.resumeWithException(it) }
}
