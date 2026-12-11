package chat.buccanet.android.ui.gatherings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import chat.buccanet.android.R
import chat.buccanet.android.ui.conversation.SheetInsets
import chat.buccanet.android.ui.conversation.SheetTitle
import chat.buccanet.android.ui.theme.ActionButton
import chat.buccanet.android.ui.theme.Spacing

/** The fewest and the most options a poll takes. */
const val FEWEST_OPTIONS = 2
const val MOST_OPTIONS = 12

/** One option being written, known by an id so the others keep their text when one is added or removed. */
private class OptionField(val id: Int, val text: TextFieldState = TextFieldState())

/** The question and options as they will be sent, or why they cannot be: blank, too few, or the same twice. */
fun pollProblem(question: String, options: List<String>): Int? {
    val filled = options.map { it.trim() }.filter { it.isNotEmpty() }
    return when {
        question.isBlank() -> R.string.poll_needs_question
        filled.size < FEWEST_OPTIONS -> R.string.poll_needs_options
        filled.map { it.lowercase() }.toSet().size != filled.size -> R.string.poll_same_option
        else -> null
    }
}

/**
 * A new poll: its question, 2 to 12 options added and removed in place, and whether several answers are allowed.
 * Send stays off, with the reason under it, until the poll can go.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PollComposer(onSend: (String, List<String>, Boolean) -> Unit, onDismiss: () -> Unit) {
    val question = rememberTextFieldState()
    var next by remember { mutableStateOf(FEWEST_OPTIONS) }
    val options = remember { mutableStateListOf(OptionField(0), OptionField(1)) }
    var multiple by rememberSaveable { mutableStateOf(false) }
    val texts = options.map { it.text.text.toString() }
    val problem = pollProblem(question.text.toString(), texts)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        contentWindowInsets = { SheetInsets },
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(bottom = Spacing.L).testTag("poll-composer"),
            verticalArrangement = Arrangement.spacedBy(Spacing.S),
        ) {
            SheetTitle(stringResource(R.string.poll_new))
            Field(question, R.string.poll_question, "poll-question")
            options.forEachIndexed { index, option ->
                key(option.id) {
                    OptionRow(option, index, removable = options.size > FEWEST_OPTIONS) { options.remove(option) }
                }
            }
            if (options.size < MOST_OPTIONS) {
                TextButton(
                    onClick = { options += OptionField(next++) },
                    modifier = Modifier.padding(horizontal = Spacing.S).testTag("poll-add-option"),
                ) {
                    Text(stringResource(R.string.poll_add_option))
                }
            }
            MultipleRow(multiple) { multiple = it }
            problem?.let {
                Text(
                    stringResource(it),
                    Modifier.padding(horizontal = Spacing.L),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            ActionButton(
                onClick = {
                    onSend(
                        question.text.toString().trim(),
                        texts.map(String::trim).filter(String::isNotEmpty),
                        multiple,
                    )
                },
                enabled = problem == null,
                modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.L).testTag("poll-send"),
            ) { Text(stringResource(R.string.poll_send)) }
        }
    }
}

@Composable
private fun Field(state: TextFieldState, label: Int, tag: String, modifier: Modifier = Modifier) {
    OutlinedTextField(
        state = state,
        modifier = modifier.fillMaxWidth().padding(horizontal = Spacing.L).testTag(tag),
        label = { Text(stringResource(label)) },
        lineLimits = TextFieldLineLimits.SingleLine,
    )
}

@Composable
private fun OptionRow(option: OptionField, index: Int, removable: Boolean, onRemove: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            state = option.text,
            modifier = Modifier.weight(1f).padding(start = Spacing.L).testTag("poll-option"),
            label = { Text(stringResource(R.string.poll_option, index + 1)) },
            lineLimits = TextFieldLineLimits.SingleLine,
        )
        IconButton(onClick = onRemove, enabled = removable, modifier = Modifier.testTag("poll-remove-option")) {
            Icon(painterResource(R.drawable.ic_close), stringResource(R.string.poll_remove_option))
        }
    }
}

@Composable
private fun MultipleRow(multiple: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(multiple, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = Spacing.L, vertical = Spacing.S).testTag("poll-multiple"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.poll_multiple), Modifier.weight(1f))
        Switch(multiple, onCheckedChange = null)
    }
}
