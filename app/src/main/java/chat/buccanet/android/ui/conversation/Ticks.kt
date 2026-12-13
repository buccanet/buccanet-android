package chat.buccanet.android.ui.conversation

import chat.buccanet.android.ui.theme.states
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.ui.theme.Buccanet
import chat.buccanet.android.ui.theme.Spacing
import chat.buccanet.android.ui.theme.commandLabel
import uniffi.buccanet_ffi.ChatMessage
import uniffi.buccanet_ffi.Delivery

/** The slot every tick takes, the same for each state, so a bubble keeps its width as its text moves on. */
private val TickSize = 16.dp

/**
 * How far a text of the person got, as the bubble shows it: a clock while it waits on the phone, one tick once the
 * relay took it, two once every other member received it, two in the read colour once they all read it, and a
 * marker when the relay refused it.
 */
enum class Tick(@param:DrawableRes val icon: Int, @param:StringRes val label: Int, @param:StringRes val word: Int) {
    PENDING(R.drawable.ic_schedule, R.string.tick_pending, R.string.tick_word_pending),
    SENT(R.drawable.ic_check, R.string.tick_sent, R.string.tick_word_sent),
    DELIVERED(R.drawable.ic_check_all, R.string.tick_delivered, R.string.tick_word_delivered),
    READ(R.drawable.ic_check_all, R.string.tick_read, R.string.tick_word_read),
    FAILED(R.drawable.ic_error, R.string.tick_failed, R.string.tick_word_failed),
}

/** The tick of a message of the person, none for the messages of others. A stored text without a state is sent. */
fun ChatMessage.tick(): Tick? {
    if (!own) return null
    return when (delivery) {
        Delivery.PENDING -> Tick.PENDING
        Delivery.FAILED -> Tick.FAILED
        Delivery.DELIVERED -> Tick.DELIVERED
        Delivery.READ -> Tick.READ
        Delivery.SENT, null -> if (seq == 0UL) Tick.PENDING else Tick.SENT
    }
}

/** The colour of a tick on my bubble: the bubble's own meta colour, the read colour, or the error colour. */
@Composable
fun tickColor(tick: Tick): Color = when (tick) {
    Tick.READ -> Buccanet.accents.readMeta
    Tick.FAILED -> Buccanet.states.error
    else -> Buccanet.accents.ownMeta
}

/** The small marks of a bubble's foot, the size of its time. */
private val MarkSize = 12.dp

/** The foot of a bubble: its marks, Edited, its time, then the tick of my texts in its fixed slot. */
@Composable
fun BubbleMeta(time: String, tick: Tick?, color: Color, marks: MetaMarks = MetaMarks()) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.XS)) {
        if (marks.disappearing) Mark(R.drawable.ic_timer, R.string.message_mark_disappearing, color, "mark-timer")
        if (marks.pinned) Mark(R.drawable.ic_pin, R.string.message_mark_pinned, color, "mark-pin")
        if (marks.starred) Mark(R.drawable.ic_star, R.string.message_mark_starred, color, "mark-star")
        if (marks.edited) {
            Text(
                stringResource(R.string.message_edited),
                Modifier.testTag("edited"),
                style = MaterialTheme.typography.labelSmall,
                color = color,
                maxLines = 1,
            )
        }
        Text(time, style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1)
        if (tick != null) {
            val tint = if (tick == Tick.FAILED && !Buccanet.terminal) Buccanet.accents.onOwnBubble else tickColor(tick)
            Icon(
                painterResource(tick.icon),
                stringResource(tick.label),
                Modifier.size(TickSize).testTag("tick"),
                tint = tint,
            )
        }
    }
}

@Composable
private fun Mark(@DrawableRes icon: Int, @StringRes label: Int, color: Color, tag: String) {
    Icon(painterResource(icon), stringResource(label), Modifier.size(MarkSize).testTag(tag), tint = color)
}

/** Under a text the relay refused: why, then Retry and Discard. The text itself stays in its bubble. */
@Composable
fun FailedActions(onRetry: () -> Unit, onDiscard: () -> Unit, modifier: Modifier = Modifier) {
    val error = Buccanet.states.error
    Row(modifier.testTag("failed"), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(R.drawable.ic_error), null, Modifier.size(TickSize), tint = error)
        Text(
            stringResource(R.string.conversation_not_sent),
            Modifier.padding(start = Spacing.XS, end = Spacing.S),
            style = MaterialTheme.typography.labelMedium,
            color = error,
        )
        TextButton(onClick = onRetry, modifier = Modifier.testTag("retry-message")) {
            Text(commandLabel(stringResource(R.string.conversation_retry)))
        }
        TextButton(onClick = onDiscard, modifier = Modifier.testTag("discard-message")) {
            Text(commandLabel(stringResource(R.string.conversation_discard)))
        }
    }
}
