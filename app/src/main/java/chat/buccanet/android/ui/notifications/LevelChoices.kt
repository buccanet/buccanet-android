package chat.buccanet.android.ui.notifications

import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import chat.buccanet.android.R
import chat.buccanet.android.ui.theme.Spacing
import uniffi.buccanet_ffi.NotificationLevel

/** Each notification level with its words, in the order the choices list them. */
val NotificationLevels: List<Pair<NotificationLevel, Int>> = listOf(
    NotificationLevel.EVERY to R.string.members_notifications_every,
    NotificationLevel.TEN_MINUTES to R.string.members_notifications_ten_minutes,
    NotificationLevel.HOURLY to R.string.members_notifications_hourly,
    NotificationLevel.MENTIONS to R.string.members_notifications_mentions,
    NotificationLevel.OFF to R.string.members_notifications_off,
)

/** The words of one level. */
@StringRes
fun levelWords(level: NotificationLevel): Int = NotificationLevels.first { it.first == level }.second

/** The levels as radio rows, [chosen] marked; null marks none, as when a room follows the default. */
@Composable
fun LevelChoices(chosen: NotificationLevel?, tagPrefix: String, onChoose: (NotificationLevel) -> Unit) {
    Column(Modifier.selectableGroup()) {
        NotificationLevels.forEach { (level, words) ->
            ChoiceRow(stringResource(words), chosen == level, "$tagPrefix-${level.name.lowercase()}") {
                onChoose(level)
            }
        }
    }
}

/** One radio row: the whole row selects, and the radio shows the state. */
@Composable
fun ChoiceRow(words: String, selected: Boolean, tag: String, onSelect: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = Spacing.TouchTarget)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
            .padding(horizontal = Spacing.L, vertical = Spacing.XS)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.S),
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(words, style = MaterialTheme.typography.bodyLarge)
    }
}
