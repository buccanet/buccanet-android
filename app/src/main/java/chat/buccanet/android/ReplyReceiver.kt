package chat.buccanet.android

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Reply typed in a message notification. The device starts if the app was closed, and the text goes through the same
 * outbox as one written in the room. The notification shows the answer; if the phone could not keep it, the
 * notification says so with the text, so nothing typed is lost.
 */
class ReplyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // The text goes as written; only a reply of nothing but spaces and line breaks stays unsent.
        val text = RemoteInput.getResultsFromIntent(intent)?.getCharSequence(KEY)?.toString()
        val roomId = intent.getStringExtra(Alerts.ROOM)
        if (text.isNullOrBlank() || roomId == null) return
        val session = (context.applicationContext as BuccanetApplication).session
        val pending = goAsync()
        scope.launch {
            try {
                session.replyFromNotification(roomId, text)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        /** The key of the reply's text in the notification's remote input. */
        const val KEY = "chat.buccanet.android.reply"
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    }
}
