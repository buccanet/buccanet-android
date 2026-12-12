package chat.buccanet.android.ui.gatherings

import kotlinx.coroutines.delay
import androidx.compose.runtime.produceState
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

/** How often the time left on a poll's deadline is read again. */
private const val MINUTE_MS = 60_000L

/** This phone's clock, read again each minute and at [until], then left alone once it has passed. */
@Composable
private fun rememberNow(until: Long?): Long {
    val now by produceState(System.currentTimeMillis(), until) {
        while (until != null && value < until) {
            delay((until - value).coerceIn(1L, MINUTE_MS))
            value = System.currentTimeMillis()
        }
    }
    return now
}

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
 * moves to the new value, the number of voters, and its closed state. Votes come from the core's tally. A poll with a
 * deadline says when it closes and turns closed when the deadline passes.
 */
@Composable
fun PollBubble(poll: PollView, ink: Color, accent: Color, actions: PollActions) {
    val closesAt = poll.closesAtMs?.toLong()
    val now = rememberNow(closesAt)
    val closed = poll.closed || (closesAt != null && now >= closesAt)
    Column(Modifier.widthIn(min = 220.dp).testTag("poll"), verticalArrangement = Arrangement.spacedBy(Spacing.XS)) {
        Text(poll.question, style = MaterialTheme.typography.titleMedium, color = ink)
        PollHint(poll, closed, closesAt?.let { it - now }, ink)
        val total = poll.options.sumOf { it.votes.toInt() }.coerceAtLeast(1)
        poll.options.forEachIndexed { index, option ->
            val state = OptionState(index, option.votes.toInt() / total.toFloat(), closed)
            OptionLine(poll, state, PollColors(ink, accent), actions)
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
        actions.onClose?.takeIf { !closed }?.let { close ->
            TextButton(onClick = close, modifier = Modifier.testTag("poll-close")) {
                Text(stringResource(R.string.poll_close), color = accent)
            }
        }
    }
}

/** When an open poll closes, in the largest whole unit left, rounded up: Closes in 3 hours. */
@Composable
private fun closingWords(leftMs: Long): String {
    val minutes = ((leftMs + MINUTE_MS - 1) / MINUTE_MS).toInt().coerceAtLeast(1)
    return when {
        minutes < MINUTES_IN_HOUR -> pluralStringResource(R.plurals.poll_closes_minutes, minutes, minutes)

        minutes < MINUTES_IN_DAY -> (minutes / MINUTES_IN_HOUR).let {
            pluralStringResource(R.plurals.poll_closes_hours, it, it)
        }

        else -> (minutes / MINUTES_IN_DAY).let { pluralStringResource(R.plurals.poll_closes_days, it, it) }
    }
}

private const val MINUTES_IN_HOUR = 60
private const val MINUTES_IN_DAY = 1_440

/** How to answer, and when the poll closes; or that it is closed. */
@Composable
private fun PollHint(poll: PollView, closed: Boolean, leftMs: Long?, ink: Color) {
    val hint = when {
        closed -> R.string.poll_closed
        poll.multiple -> R.string.poll_pick_several
        else -> R.string.poll_pick_one
    }
    val style = MaterialTheme.typography.labelMedium
    Text(stringResource(hint), style = style, color = ink.copy(alpha = 0.7f))
    if (!closed && leftMs != null) {
        Text(closingWords(leftMs), Modifier.testTag("poll-closes"), style = style, color = ink)
    }
}

/** One option's line: which it is, its share of the votes, and whether the poll still takes votes. */
private class OptionState(val index: Int, val share: Float, val closed: Boolean)

/** The colours of a poll in its bubble: its text and its bars. */
private class PollColors(val ink: Color, val accent: Color)

@Composable
private fun OptionLine(poll: PollView, state: OptionState, colors: PollColors, actions: PollActions) {
    val (index, share, closed) = Triple(state.index, state.share, state.closed)
    val (ink, accent) = colors.ink to colors.accent
    val option = poll.options[index]
    val shown by animateFloatAsState(share, tween(BAR_MS), label = "poll bar")
    val vote = { actions.onVote(nextChoices(poll, index)) }
    Column(Modifier.fillMaxWidth().clickable(enabled = !closed, onClick = vote).testTag("poll-option-line")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (poll.multiple) {
                Checkbox(option.mine, onCheckedChange = null, enabled = !closed)
            } else {
                RadioButton(
                    option.mine,
                    onClick = null,
                    enabled = !closed,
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
