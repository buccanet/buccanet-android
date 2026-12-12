package chat.buccanet.android.ui.notifications

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.NotificationManagerCompat.IMPORTANCE_NONE
import androidx.lifecycle.compose.LifecycleResumeEffect
import chat.buccanet.android.Alerts
import chat.buccanet.android.R
import chat.buccanet.android.ui.theme.Spacing

/** What Android itself holds back, apart from the app's own choices: all its notifications, or those of messages. */
enum class SystemBlock { NONE, APP, MESSAGES }

/** Reads whether Android lets this app notify, and whether the person turned the messages channel off there. */
fun systemBlock(context: Context): SystemBlock {
    val manager = NotificationManagerCompat.from(context)
    if (!manager.areNotificationsEnabled()) return SystemBlock.APP
    val messagesOff = manager.getNotificationChannelCompat(Alerts.MESSAGES)?.importance == IMPORTANCE_NONE
    return if (messagesOff) SystemBlock.MESSAGES else SystemBlock.NONE
}

/**
 * Says when Android blocks this app's notifications or its messages channel, which the app's own settings cannot
 * undo, with the way to Android's settings. It reads again each time the screen comes back.
 */
@Composable
fun SystemBlockNotice() {
    val context = LocalContext.current
    var block by remember { mutableStateOf(systemBlock(context)) }
    LifecycleResumeEffect(Unit) {
        block = systemBlock(context)
        onPauseOrDispose { }
    }
    if (block == SystemBlock.NONE) return
    val words = if (block == SystemBlock.APP) R.string.notify_blocked_app else R.string.notify_blocked_messages
    Column(Modifier.fillMaxWidth().padding(horizontal = Spacing.L).testTag("notify-blocked")) {
        Text(
            stringResource(words),
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium,
        )
        TextButton(onClick = { context.startActivity(systemSettings(context, block)) }) {
            Text(stringResource(R.string.notify_open_android_settings))
        }
    }
}

/** Android's page for this app's notifications, or for its messages channel. */
private fun systemSettings(context: Context, block: SystemBlock): Intent {
    val intent = if (block == SystemBlock.MESSAGES) {
        Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_CHANNEL_ID, Alerts.MESSAGES)
    } else {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
    }
    return intent.putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}
