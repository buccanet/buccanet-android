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
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat

/** The newest lines a room's notification keeps. */
private const val KEPT_LINES = 8

/** One line of a room's notification: who wrote it, by a stable key, what, and when. Null [sender] is the person. */
class AlertLine(val sender: String?, val senderKey: String?, val text: String, val atMs: Long)

/** The room a message notification is about: its id, its name in a group, and whether it is locked. */
class AlertRoom(val roomId: String, val groupName: String?, val locked: Boolean)

/**
 * System notifications for what needs the person: a join request, or messages while their room is out of sight.
 * Messages fold into one notification per room in the conversation style, updated as they arrive, with a Reply
 * action that sends through the outbox. A locked room's notification says only "New message".
 */
class Alerts(private val context: Context) {
    private val manager = NotificationManagerCompat.from(context)
    private val lines = mutableMapOf<String, MutableList<AlertLine>>()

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

    fun joinRequest(title: String, body: String, roomId: String, tag: String) {
        val notification = base(JOINS, roomId).setContentTitle(title).setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body)).build()
        post(tag, JOIN_ID, notification)
    }

    /** Adds a line to its room's notification and shows it again. */
    @Synchronized
    fun message(room: AlertRoom, line: AlertLine) {
        val kept = lines.getOrPut(room.roomId) { mutableListOf() }
        kept += line
        while (kept.size > KEPT_LINES) kept.removeAt(0)
        show(room, kept)
    }

    /** The person answered from the notification: the answer joins the lines, with no new alert. */
    @Synchronized
    fun replied(room: AlertRoom, text: String) {
        val kept = lines.getOrPut(room.roomId) { mutableListOf() }
        kept += AlertLine(null, null, text, System.currentTimeMillis())
        show(room, kept, quiet = true)
    }

    private fun show(room: AlertRoom, kept: List<AlertLine>, quiet: Boolean = false) {
        val builder =
            base(MESSAGES, room.roomId).setOnlyAlertOnce(quiet).setCategory(NotificationCompat.CATEGORY_MESSAGE)
        if (room.locked) {
            builder.setContentTitle(context.getString(R.string.app_name_buccanet))
                .setContentText(context.getString(R.string.alert_locked_message))
        } else {
            builder.setStyle(style(room, kept)).addAction(replyAction(room.roomId))
        }
        post(room.roomId, MESSAGE_ID, builder.build())
    }

    private fun style(room: AlertRoom, kept: List<AlertLine>): NotificationCompat.MessagingStyle {
        val me = Person.Builder().setName(context.getString(R.string.alert_you)).build()
        val style = NotificationCompat.MessagingStyle(me)
            .setConversationTitle(room.groupName)
            .setGroupConversation(room.groupName != null)
        kept.forEach { line ->
            val person = line.sender?.let { Person.Builder().setName(it).setKey(line.senderKey).build() }
            style.addMessage(line.text, line.atMs, person)
        }
        return style
    }

    /** Reply, typed in the notification, which the outbox sends like a text written in the room. */
    private fun replyAction(roomId: String): NotificationCompat.Action {
        val input = RemoteInput.Builder(ReplyReceiver.KEY).setLabel(context.getString(R.string.alert_reply)).build()
        val intent = Intent(context, ReplyReceiver::class.java).putExtra(ROOM, roomId)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        val pending = PendingIntent.getBroadcast(context, roomId.hashCode(), intent, flags)
        return NotificationCompat.Action.Builder(R.drawable.ic_reply, context.getString(R.string.alert_reply), pending)
            .addRemoteInput(input)
            .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_REPLY)
            .setShowsUserInterface(false)
            .build()
    }

    fun clear(tag: String) = manager.cancel(tag, JOIN_ID)

    /** Takes down a room's notification, as reading the room here or on another device does. */
    @Synchronized
    fun clearRoom(roomId: String) {
        lines.remove(roomId)
        manager.cancel(roomId, MESSAGE_ID)
    }

    /** Takes down every notification, once the device they were about is gone. */
    @Synchronized
    fun clearAll() {
        lines.clear()
        manager.cancelAll()
    }

    private fun base(channel: String, roomId: String) = NotificationCompat.Builder(context, channel)
        .setSmallIcon(R.drawable.ic_notification)
        .setAutoCancel(true)
        .setContentIntent(opening(roomId))

    private fun post(tag: String, id: Int, notification: android.app.Notification) {
        // Android 13 and later ask the person first; earlier versions allow until they turn it off.
        val granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted || !manager.areNotificationsEnabled()) return
        manager.notify(tag, id, notification)
    }

    private fun opening(roomId: String): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .putExtra(ROOM, roomId)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        return PendingIntent.getActivity(context, roomId.hashCode(), intent, flags)
    }

    companion object {
        /** The extra that names the room a notification opens or answers. */
        const val ROOM = "chat.buccanet.android.room"
        private const val JOINS = "joins"

        /** The channel of message notifications, which the person can turn off in Android's settings. */
        const val MESSAGES = "messages"
        private const val JOIN_ID = 1
        private const val MESSAGE_ID = 2
    }
}
