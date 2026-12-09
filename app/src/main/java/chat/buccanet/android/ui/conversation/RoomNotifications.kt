package chat.buccanet.android.ui.conversation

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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import chat.buccanet.android.Session
import chat.buccanet.android.ui.theme.SectionTitle
import kotlinx.coroutines.launch
import uniffi.buccanet_ffi.NotificationLevel
import uniffi.buccanet_ffi.RoomInfo

/** The words of each choice, in the order the sheet lists them. */
private val LEVELS = listOf(
    NotificationLevel.EVERY to "Every message",
    NotificationLevel.TEN_MINUTES to "At most one every 10 minutes",
    NotificationLevel.HOURLY to "At most one an hour",
    NotificationLevel.OFF to "Off",
)

/** How often the room notifies this phone, closed app included; the relay keeps to it for each wake. */
@Composable
fun RoomNotifications(session: Session, room: RoomInfo) {
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxWidth()) {
        SectionTitle("Notifications")
        Column(Modifier.selectableGroup()) {
            LEVELS.forEach { (level, label) ->
                val choose = {
                    scope.launch { runCatching { session.push.setRoomNotifications(room.roomId, level) }.onFailure { session.fail(it) } }
                    Unit
                }
                LevelRow(label, selected = room.notifications == level, onSelect = choose, tag = "notifications-${level.name.lowercase()}")
            }
        }
    }
}

@Composable
private fun LevelRow(label: String, selected: Boolean, onSelect: () -> Unit, tag: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}
