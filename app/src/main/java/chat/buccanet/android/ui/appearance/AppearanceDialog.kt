package chat.buccanet.android.ui.appearance

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.ui.theme.LocalAppearance
import chat.buccanet.android.ui.theme.Preset
import chat.buccanet.android.ui.theme.Spacing
import chat.buccanet.android.ui.theme.palette

// These dimensions draw a preset's thumbnail: its frame, its corner radius and the width of its two lines.
private val SwatchWidth = 56.dp
private val SwatchHeight = 44.dp
private val SwatchRadius = 10.dp
private val AgentLineWidth = 30.dp
private val OwnLineWidth = 26.dp

/** Picks the preset. The whole app changes at once and keeps the choice. */
@Composable
fun AppearanceDialog(onDismiss: () -> Unit) {
    val store = LocalAppearance.current
    val chosen by store.preset.collectAsState()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.appearance_title)) },
        text = {
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(Spacing.XS)) {
                Preset.entries.forEach { preset ->
                    PresetOption(preset, selected = preset == chosen, onSelect = { store.choose(preset) })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("appearance-done")) {
                Text(stringResource(R.string.common_done))
            }
        },
    )
}

@Composable
private fun PresetOption(preset: Preset, selected: Boolean, onSelect: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
            .padding(vertical = Spacing.S).testTag("preset-${preset.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.M),
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.XXS)) {
            Text(stringResource(preset.label), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(preset.summary),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        PresetSwatch(preset)
    }
}

/** Draws a thumbnail of the preset with its ground, an agent's line and one of mine. */
@Composable
private fun PresetSwatch(preset: Preset) {
    val palette = palette(preset, isSystemInDarkTheme())
    val terminal = preset == Preset.TERMINAL
    val bar = RoundedCornerShape(if (terminal) 1.dp else 6.dp)
    val frame = RoundedCornerShape(SwatchRadius)
    val line = if (terminal) 5.dp else 10.dp
    Column(
        Modifier.size(width = SwatchWidth, height = SwatchHeight).clip(frame).background(palette.scheme.background)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, frame).padding(Spacing.S),
        verticalArrangement = Arrangement.spacedBy(Spacing.XS),
    ) {
        val agent = if (terminal) palette.accents.agentInk else palette.accents.agentBubble
        Box(Modifier.size(width = AgentLineWidth, height = line).background(agent, bar))
        Box(
            Modifier.align(if (terminal) Alignment.Start else Alignment.End)
                .size(width = OwnLineWidth, height = line).background(palette.accents.action, bar),
        )
    }
}
