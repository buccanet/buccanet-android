package chat.buccanet.android.ui.gatherings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.ui.conversation.SheetInsets
import chat.buccanet.android.ui.conversation.SheetTitle
import chat.buccanet.android.ui.theme.SectionTitle
import chat.buccanet.android.ui.theme.Spacing
import uniffi.buccanet_ffi.PollView

/** How long a result bar takes to reach its new share. */
private const val BAR_MS = 300

/** What a poll's bubble does: vote, see the voters, and close it for its author. */
class PollActions(val onVote: (List<Int>) -> Unit, val onDetails: () -> Unit, val onClose: (() -> Unit)?)

/** The person's choices after a tap on option [index]: it replaces the choice of a single answer poll, or toggles. */
fun nextChoices(poll: PollView, index: Int): List<Int> {
    val mine = poll.options.indices.filter { poll.options[it].mine }
    return when {
        poll.multiple && index in mine -> mine - index
        poll.multiple -> (mine + index).sorted()
        index in mine -> emptyList()
        else -> listOf(index)
    }
}

/**
 * A poll in its bubble: the question, each option with the person's choice marked, its count and a bar whose share
 * moves to the new value, the number of voters, and its closed state. Votes come from the core's tally.
 */
@Composable
fun PollBubble(poll: PollView, ink: Color, accent: Color, actions: PollActions) {
    Column(Modifier.widthIn(min = 220.dp).testTag("poll"), verticalArrangement = Arrangement.spacedBy(Spacing.XS)) {
        Text(poll.question, style = MaterialTheme.typography.titleMedium, color = ink)
        val hint = when {
            poll.closed -> R.string.poll_closed
            poll.multiple -> R.string.poll_pick_several
            else -> R.string.poll_pick_one
        }
        Text(stringResource(hint), style = MaterialTheme.typography.labelMedium, color = ink.copy(alpha = 0.7f))
        val total = poll.options.sumOf { it.votes.toInt() }.coerceAtLeast(1)
        poll.options.forEachIndexed { index, option ->
            OptionLine(poll, index, option.votes.toInt() / total.toFloat(), ink, accent, actions)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            val voters = poll.voters.toInt()
            Text(
                pluralStringResource(R.plurals.poll_voters, voters, voters),
                Modifier.weight(1f),
                style = MaterialTheme.typography.labelMedium,
                color = ink,
            )
            TextButton(onClick = actions.onDetails, modifier = Modifier.testTag("poll-details")) {
                Text(stringResource(R.string.poll_see_votes), color = accent)
            }
        }
        actions.onClose?.takeIf { !poll.closed }?.let { close ->
            TextButton(onClick = close, modifier = Modifier.testTag("poll-close")) {
                Text(stringResource(R.string.poll_close), color = accent)
            }
        }
    }
}

@Composable
private fun OptionLine(poll: PollView, index: Int, share: Float, ink: Color, accent: Color, actions: PollActions) {
    val option = poll.options[index]
    val shown by animateFloatAsState(share, tween(BAR_MS), label = "poll bar")
    val vote = { actions.onVote(nextChoices(poll, index)) }
    Column(Modifier.fillMaxWidth().clickable(enabled = !poll.closed, onClick = vote).testTag("poll-option-line")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (poll.multiple) {
                Checkbox(option.mine, onCheckedChange = null, enabled = !poll.closed)
            } else {
                RadioButton(
                    option.mine,
                    onClick = null,
                    enabled = !poll.closed,
                )
            }
            Text(
                option.text,
                Modifier.weight(1f).padding(start = Spacing.XS),
                color = ink,
                fontWeight = if (option.mine) FontWeight.SemiBold else null,
            )
            Text(
                "${option.votes}",
                color = ink,
                style = MaterialTheme.typography.labelLarge.merge(TextStyle(fontFeatureSettings = "tnum")),
            )
        }
        Box(Modifier.fillMaxWidth().height(6.dp).clip(MaterialTheme.shapes.small).background(ink.copy(alpha = 0.15f))) {
            Box(Modifier.fillMaxWidth(shown).height(6.dp).clip(MaterialTheme.shapes.small).background(accent))
        }
    }
}

/** Who voted for what, option by option, as the core lists the voters. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PollDetails(poll: PollView, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, contentWindowInsets = { SheetInsets }) {
        SheetTitle(poll.question)
        LazyColumn(Modifier.fillMaxWidth().padding(bottom = Spacing.XL).testTag("poll-voters")) {
            poll.options.forEachIndexed { index, option ->
                item(key = "option-$index") { SectionTitle("${option.text} · ${option.votes}") }
                option.voters.forEachIndexed { at, name ->
                    item(key = "voter-$index-$at") {
                        Text(name, Modifier.padding(horizontal = Spacing.L, vertical = Spacing.XS))
                    }
                }
            }
        }
    }
}
