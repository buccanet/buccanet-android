package chat.buccanet.android.ui.conversation

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.ui.theme.SectionTitle
import chat.buccanet.android.ui.theme.Spacing
import kotlinx.coroutines.launch
import uniffi.buccanet_ffi.NotificationLevel
import uniffi.buccanet_ffi.RoomInfo

/** The resource id of each choice's words, in the order the sheet lists them. */
private val LEVELS: List<Pair<NotificationLevel, Int>> = listOf(
    NotificationLevel.EVERY to R.string.members_notifications_every,
    NotificationLevel.TEN_MINUTES to R.string.members_notifications_ten_minutes,
    NotificationLevel.HOURLY to R.string.members_notifications_hourly,
    NotificationLevel.MENTIONS to R.string.members_notifications_mentions,
    NotificationLevel.OFF to R.string.members_notifications_off,
)

/** How often the room notifies this phone, closed app included; the relay keeps to it for each wake. */
@Composable
fun RoomNotifications(session: Session, room: RoomInfo) {
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxWidth()) {
        SectionTitle(stringResource(R.string.members_notifications_title))
        Column(Modifier.selectableGroup()) {
            LEVELS.forEach { (level, label) ->
                val choose = {
                    scope.launch {
                        runCatching { session.push.setRoomNotifications(room.roomId, level) }
                            .onFailure { session.fail(it) }
                    }
                    Unit
                }
                val tag = "notifications-${level.name.lowercase()}"
                LevelRow(label, selected = room.notifications == level, onSelect = choose, tag = tag)
            }
        }
    }
}

@Composable
private fun LevelRow(@StringRes label: Int, selected: Boolean, onSelect: () -> Unit, tag: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
            .padding(horizontal = Spacing.L, vertical = Spacing.XS)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.S),
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(stringResource(label), style = MaterialTheme.typography.bodyLarge)
    }
}
