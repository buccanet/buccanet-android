package chat.buccanet.android.ui.newgroup

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import chat.buccanet.android.R
import chat.buccanet.android.ui.roominfo.RoomSettings
import chat.buccanet.android.ui.roominfo.SettingsChoices
import chat.buccanet.android.ui.theme.Spacing

/** How people join the group, then the settings its details show later, all changeable after by an admin. */
@Composable
fun SettingsStep(choices: GroupChoices, onChoices: (GroupChoices) -> Unit, modifier: Modifier) {
    Column(modifier.verticalScroll(rememberScrollState())) {
        ApprovalSwitch(choices.approval, onChange = { onChoices(choices.copy(approval = it)) })
        val settings = RoomSettings(choices.adminsOnly, choices.disappearingSecs, choices.shareHistory)
        SettingsChoices(settings, enabled = true) { onChoices(choices.withSettings(it)) }
    }
}

/** Toggles approval from the whole row, so the target is the row and the switch only shows the state. */
@Composable
private fun ApprovalSwitch(approval: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(approval, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = Spacing.L, vertical = Spacing.M).testTag("group-approval"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.dialogs_approve_joins), style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(R.string.dialogs_approve_joins_detail),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(approval, onCheckedChange = null)
    }
}
