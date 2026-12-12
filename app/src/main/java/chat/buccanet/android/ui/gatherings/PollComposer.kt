package chat.buccanet.android.ui.gatherings

import androidx.compose.material3.AlertDialog
import chat.buccanet.android.PollDraft
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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

/** How long a poll may stay open before it closes by itself: no deadline, an hour, a day or a week. */
private val Deadlines: List<Pair<Long?, Int>> = listOf(
    null to R.string.poll_deadline_none,
    3_600_000L to R.string.poll_deadline_hour,
    86_400_000L to R.string.poll_deadline_day,
    604_800_000L to R.string.poll_deadline_week,
)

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
 * A new poll: its question, 2 to 12 options added and removed in place, whether several answers are allowed, and how
 * long it stays open. Send stays off, with the reason under it, until the poll can go.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PollComposer(onSend: (PollDraft) -> Unit, onDismiss: () -> Unit) {
    val question = rememberTextFieldState()
    var next by remember { mutableStateOf(FEWEST_OPTIONS) }
    val options = remember { mutableStateListOf(OptionField(0), OptionField(1)) }
    var multiple by rememberSaveable { mutableStateOf(false) }
    var openForMs by rememberSaveable { mutableStateOf<Long?>(null) }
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
            DeadlineRow(openForMs) { openForMs = it }
            problem?.let {
                Text(
                    stringResource(it),
                    Modifier.padding(horizontal = Spacing.L),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            ActionButton(
                onClick = {
                    val filled = texts.map(String::trim).filter(String::isNotEmpty)
                    onSend(PollDraft(question.text.toString().trim(), filled, multiple, openForMs))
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

/** How long the poll stays open, one chip each; the core closes it at the deadline and refuses later votes. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DeadlineRow(openForMs: Long?, onChange: (Long?) -> Unit) {
    Column(Modifier.padding(horizontal = Spacing.L)) {
        Text(stringResource(R.string.poll_deadline), style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.S), modifier = Modifier.testTag("poll-deadline")) {
            Deadlines.forEach { (ms, words) ->
                FilterChip(
                    selected = openForMs == ms,
                    onClick = { onChange(ms) },
                    label = { Text(stringResource(words)) },
                )
            }
        }
    }
}

/** A new question for a poll of the person, within the edit window; its options and votes stay as they are. */
@Composable
fun PollQuestionDialog(current: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    val question = rememberTextFieldState(current)
    val written = question.text.toString()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.poll_edit_question)) },
        text = { Field(question, R.string.poll_question, "poll-edit-question") },
        confirmButton = {
            TextButton(
                onClick = { onSave(written.trim()) },
                enabled = written.isNotBlank() && written.trim() != current,
                modifier = Modifier.testTag("poll-edit-save"),
            ) { Text(stringResource(R.string.common_done)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}
