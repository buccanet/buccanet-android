package chat.buccanet.android

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import uniffi.buccanet_ffi.ChatMessage
import uniffi.buccanet_ffi.RsvpAnswer

/** How long before an event its reminder shows. */
private const val AHEAD_MS = 15 * 60 * 1000L

/**
 * A reminder before each event of the person's rooms, kept by the event's message id: a changed time moves it, a
 * cancellation or Declined takes it away. The alarm is inexact, which needs no special permission; the reminder may
 * come a few minutes early or late.
 */
class Reminders(private val context: Context) {
    private val alarms = context.getSystemService(AlarmManager::class.java)

    init {
        NotificationManagerCompat.from(context).createNotificationChannel(
            NotificationChannelCompat.Builder(CHANNEL, NotificationManagerCompat.IMPORTANCE_DEFAULT)
                .setName(context.getString(R.string.reminder_channel)).build(),
        )
    }

    /** Sets, moves or takes away the reminder of a message's event. */
    fun sync(message: ChatMessage) {
        val event = message.event ?: return
        val pending = intent(message, event.info.title, event.info.startsAt)
        val start = runCatching { OffsetDateTime.parse(event.info.startsAt).toInstant().toEpochMilli() }.getOrNull()
        val due = start?.minus(AHEAD_MS)
        if (event.info.cancelled || event.mine == RsvpAnswer.DECLINED || due == null ||
            due < System.currentTimeMillis()
        ) {
            alarms.cancel(pending)
            return
        }
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, due, pending)
    }

    private fun intent(message: ChatMessage, title: String, startsAt: String): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java)
            .putExtra(Alerts.ROOM, message.roomId)
            .putExtra(TITLE, title)
            .putExtra(STARTS, startsAt)
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        return PendingIntent.getBroadcast(context, message.id.hashCode(), intent, flags)
    }

    companion object {
        const val CHANNEL = "reminders"
        const val TITLE = "chat.buccanet.android.title"
        const val STARTS = "chat.buccanet.android.starts"
    }
}

/** Shows an event's reminder: its title and when it starts in the person's zone; a tap opens its room. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(Reminders.TITLE) ?: return
        val roomId = intent.getStringExtra(Alerts.ROOM) ?: return
        val start = intent.getStringExtra(Reminders.STARTS)?.let {
            runCatching { OffsetDateTime.parse(it).atZoneSameInstant(ZoneId.systemDefault()) }.getOrNull()
        }
        val time = start?.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)).orEmpty()
        val open = Intent(context, MainActivity::class.java).putExtra(Alerts.ROOM, roomId)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val tap =
            PendingIntent.getActivity(
                context,
                roomId.hashCode(),
                open,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        val notification = NotificationCompat.Builder(context, Reminders.CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(context.getString(R.string.reminder_body, time))
            .setContentIntent(tap)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(title.hashCode(), notification) }
    }
}
