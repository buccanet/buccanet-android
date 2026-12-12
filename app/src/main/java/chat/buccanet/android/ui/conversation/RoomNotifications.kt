package chat.buccanet.android.ui.conversation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.ui.notifications.ChoiceRow
import chat.buccanet.android.ui.notifications.LevelChoices
import chat.buccanet.android.ui.notifications.SystemBlockNotice
import chat.buccanet.android.ui.notifications.levelWords
import chat.buccanet.android.ui.theme.SectionTitle
import uniffi.buccanet_ffi.NotificationDefaults
import uniffi.buccanet_ffi.RoomInfo

/**
 * How often the room notifies this phone, closed app included; the relay keeps to it for each wake. A room follows the
 * default for direct chats or for groups until the person chooses for it, and Default brings it back. Android's own
 * block shows first, since no choice here can lift it.
 */
@Composable
fun RoomNotifications(session: Session, room: RoomInfo) {
    val defaults by produceState<NotificationDefaults?>(null, room.notificationsChosen) {
        value = runCatching { session.push.defaults() }.getOrNull()
    }
    Column(Modifier.fillMaxWidth()) {
        SectionTitle(stringResource(R.string.members_notifications_title))
        SystemBlockNotice()
        defaults?.let { known ->
            val level = if (room.peer != null) known.direct else known.groups
            val words = stringResource(R.string.notify_default, stringResource(levelWords(level)))
            ChoiceRow(words, !room.notificationsChosen, "notifications-default") {
                session.launch { runCatching { session.push.useDefault(room.roomId) }.onFailure(session::fail) }
            }
        }
        LevelChoices(room.notifications.takeIf { room.notificationsChosen }, "notifications") { level ->
            session.launch {
                runCatching { session.push.setRoomNotifications(room.roomId, level) }.onFailure(session::fail)
            }
        }
    }
}
