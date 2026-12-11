package chat.buccanet.android.ui.rooms

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import chat.buccanet.android.R
import chat.buccanet.android.ui.theme.Spacing
import uniffi.buccanet_ffi.ChatList

/**
 * The lists a room belongs to, ticked: a room may sit in several lists and stays one room. [onSave] takes the ids
 * ticked; a list made here is created at once and ticked.
 */
@Composable
fun RoomListsDialog(
    lists: List<ChatList>,
    chosen: List<String>,
    onCreate: (String) -> Unit,
    onSave: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    var ticked by rememberSaveable { mutableStateOf(chosen.toSet()) }
    val name = rememberTextFieldState()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.lists_title)) },
        text = {
            Column {
                lists.forEach { list ->
                    Row(
                        Modifier.fillMaxWidth().toggleable(list.id in ticked, role = Role.Checkbox) {
                            ticked = if (it) ticked + list.id else ticked - list.id
                        }.padding(vertical = Spacing.XS).testTag("list-choice"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.S),
                    ) {
                        Checkbox(list.id in ticked, onCheckedChange = null)
                        Text(list.name, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                NewListField(name, onCreate = {
                    onCreate(it)
                    name.edit { replace(0, length, "") }
                })
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(ticked.toList()) }, modifier = Modifier.testTag("lists-save")) {
                Text(stringResource(R.string.common_done))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}

@Composable
private fun NewListField(name: androidx.compose.foundation.text.input.TextFieldState, onCreate: (String) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            state = name,
            modifier = Modifier.weight(1f).testTag("list-name"),
            label = { Text(stringResource(R.string.lists_new)) },
            lineLimits = TextFieldLineLimits.SingleLine,
        )
        TextButton(
            onClick = { onCreate(name.text.toString().trim()) },
            enabled = name.text.isNotBlank(),
            modifier = Modifier.testTag("list-create"),
        ) { Text(stringResource(R.string.common_add)) }
    }
}

/** Renames a list, or deletes it; its rooms stay, out of the list. */
@Composable
fun EditListDialog(list: ChatList, onRename: (String) -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    val name = rememberTextFieldState(list.name)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.lists_edit_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.S)) {
                OutlinedTextField(
                    state = name,
                    modifier = Modifier.fillMaxWidth().testTag("list-rename"),
                    label = { Text(stringResource(R.string.lists_name)) },
                    lineLimits = TextFieldLineLimits.SingleLine,
                )
                Text(stringResource(R.string.lists_delete_note), style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = onDelete, modifier = Modifier.testTag("list-delete")) {
                    Text(stringResource(R.string.lists_delete), color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onRename(name.text.toString().trim()) }, enabled = name.text.isNotBlank()) {
                Text(stringResource(R.string.common_done))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}
