package chat.buccanet.android

import android.annotation.SuppressLint
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

/** Firebase hands a high priority message about this long to its handler before Android may stop the process. */
private const val WAKE_MS = 18_000L

/**
 * The pushes that wake the app. A push carries nothing of what arrived: the session starts if this process had not,
 * syncs once, and the notifications follow from what the sync brings.
 */
// The app runs in installation ID mode, where Firebase hands the ID to onRegistered and onNewToken is deprecated.
@SuppressLint("MissingFirebaseInstanceTokenRefresh")
class BuccanetMessagingService : FirebaseMessagingService() {
    private val session get() = (application as BuccanetApplication).session

    override fun onRegistered(installationId: String) {
        runBlocking { session.push.registered(installationId) }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        runBlocking { withTimeoutOrNull(WAKE_MS) { session.wake() } }
    }
}
