package chat.buccanet.android

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/**
 * System notifications for what needs the person: a join request, or a message while its room
 * is out of sight. Opening one brings the app to that room.
 */
class Alerts(private val context: Context) {
    private val manager = NotificationManagerCompat.from(context)

    init {
        manager.createNotificationChannelsCompat(
            listOf(
                NotificationChannelCompat.Builder(JOINS, NotificationManagerCompat.IMPORTANCE_HIGH)
                    .setName(context.getString(R.string.alert_channel_joins)).build(),
                NotificationChannelCompat.Builder(MESSAGES, NotificationManagerCompat.IMPORTANCE_HIGH)
                    .setName(context.getString(R.string.alert_channel_messages)).build(),
            ),
        )
    }

    fun joinRequest(title: String, body: String, roomId: String, tag: String) = post(JOINS, title, body, roomId, tag)

    fun message(title: String, body: String, roomId: String, tag: String) = post(MESSAGES, title, body, roomId, tag)

    fun clear(tag: String) = manager.cancel(tag, ID)

    /** Takes down a room's message notifications, which carry the tag `<room>/<seq>`. */
    fun clearRoom(roomId: String) {
        manager.activeNotifications
            .filter { it.id == ID && it.tag?.startsWith("$roomId/") == true }
            .forEach { manager.cancel(it.tag, ID) }
    }

    /** Takes down every notification, once the device they were about is gone. */
    fun clearAll() = manager.cancelAll()

    private fun post(channel: String, title: String, body: String, roomId: String, tag: String) {
        // Android 13 and later ask the person first; earlier versions allow until they turn it off.
        val granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted || !manager.areNotificationsEnabled()) return
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setGroup(roomId)
            .setAutoCancel(true)
            .setContentIntent(opening(roomId))
            .build()
        manager.notify(tag, ID, notification)
    }

    private fun opening(roomId: String): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .putExtra(ROOM, roomId)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        return PendingIntent.getActivity(context, roomId.hashCode(), intent, flags)
    }

    companion object {
        /** The extra that names the room a notification opens. */
        const val ROOM = "chat.buccanet.android.room"
        private const val JOINS = "joins"
        private const val MESSAGES = "messages"
        private const val ID = 1
    }
}
