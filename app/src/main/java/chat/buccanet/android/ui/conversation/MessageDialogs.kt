package chat.buccanet.android.ui.conversation

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import chat.buccanet.android.PinLength
import chat.buccanet.android.R
import chat.buccanet.android.ui.theme.Spacing

/** The words of each pin length. */
private val PinWords = listOf(
    PinLength.DAY to R.string.pin_day,
    PinLength.WEEK to R.string.pin_week,
    PinLength.MONTH to R.string.pin_month,
)

/** How long a message stays pinned for every member: 24 hours, 7 days or 30 days. */
@Composable
fun PinDialog(onPin: (PinLength) -> Unit, onDismiss: () -> Unit) {
    var chosen by rememberSaveable { mutableStateOf(PinLength.WEEK) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pin_title)) },
        text = {
            Column(Modifier.selectableGroup()) {
                Text(stringResource(R.string.pin_body), style = MaterialTheme.typography.bodyMedium)
                PinWords.forEach { (length, words) ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = Spacing.TouchTarget)
                            .selectable(chosen == length, role = Role.RadioButton) { chosen = length }
                            .padding(vertical = Spacing.XS).testTag("pin-${length.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.S),
                    ) {
                        RadioButton(chosen == length, onClick = null)
                        Text(stringResource(words))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onPin(chosen) }, modifier = Modifier.testTag("pin-confirm")) {
                Text(stringResource(R.string.pin_confirm))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}

/**
 * Deleting messages: for the person's devices alone, with Undo after, or for every member when the core allows it on
 * every message chosen. The dialog says what each one does.
 */
@Composable
fun DeleteDialog(
    count: Int,
    forEveryone: Boolean,
    onForMe: () -> Unit,
    onForEveryone: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(pluralStringResource(R.plurals.delete_title, count, count)) },
        text = {
            val words = if (forEveryone) R.string.delete_body_both else R.string.delete_body_me
            Text(stringResource(words))
        },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                if (forEveryone) {
                    TextButton(onClick = onForEveryone, modifier = Modifier.testTag("delete-everyone")) {
                        Text(stringResource(R.string.delete_for_everyone), color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onForMe, modifier = Modifier.testTag("delete-me")) {
                    Text(stringResource(R.string.delete_for_me), color = MaterialTheme.colorScheme.error)
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
            }
        },
    )
}
