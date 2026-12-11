package chat.buccanet.android.ui.gatherings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.ui.theme.Spacing
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import uniffi.buccanet_ffi.EventView
import uniffi.buccanet_ffi.RsvpAnswer

/** What an event's card does: answer, and for its author edit or cancel. */
class EventActions(val onAnswer: (RsvpAnswer) -> Unit, val onEdit: (() -> Unit)?, val onCancel: (() -> Unit)?)

/** When an event takes place, in the person's own zone: its day and start, and its end the same day or another. */
fun whenText(start: ZonedDateTime?, end: ZonedDateTime?): String {
    start ?: return ""
    val day = start.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL))
    val time = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
    val from = start.format(time)
    if (end == null) return "$day, $from"
    val until = if (end.toLocalDate() ==
        start.toLocalDate()
    ) {
        end.format(time)
    } else {
        end.format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT))
    }
    return "$day, $from – $until".replace(" – ", " to ")
}

/**
 * An event in its bubble: its title, when it takes place in the person's time zone, where, what, then Going, Maybe
 * and Declined with their counts and the person's answer chosen. A cancelled event says so and takes no answer.
 */
@Composable
fun EventBubble(event: EventView, ink: Color, accent: Color, actions: EventActions) {
    val info = event.info
    Column(Modifier.widthIn(min = 220.dp).testTag("event"), verticalArrangement = Arrangement.spacedBy(Spacing.XS)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.S)) {
            Icon(painterResource(R.drawable.ic_event), null, Modifier.size(20.dp), tint = accent)
            Text(
                info.title,
                style = MaterialTheme.typography.titleMedium,
                color = ink,
                textDecoration = if (info.cancelled) TextDecoration.LineThrough else null,
            )
        }
        if (info.cancelled) {
            Text(
                stringResource(R.string.event_cancelled),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.labelLarge,
            )
        }
        Text(
            whenText(zoned(info.startsAt), info.endsAt?.let { zoned(it) }),
            color = ink,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.testTag("event-when"),
        )
        info.location?.let { Text(it, color = ink.copy(alpha = 0.8f), style = MaterialTheme.typography.bodyMedium) }
        info.description?.let { Text(it, color = ink.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall) }
        if (!info.cancelled) Answers(event, actions)
        AuthorRow(info.cancelled, actions, accent)
    }
}

@Composable
private fun Answers(event: EventView, actions: EventActions) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.XS)) {
        Answer(RsvpAnswer.GOING, R.string.event_going, event.going.size, event.mine, actions)
        Answer(RsvpAnswer.MAYBE, R.string.event_maybe, event.maybe.size, event.mine, actions)
        Answer(RsvpAnswer.DECLINED, R.string.event_declined, event.declined.size, event.mine, actions)
    }
}

/** One answer: chosen when it is the person's, and choosing it again takes the answer back. */
@Composable
private fun Answer(answer: RsvpAnswer, label: Int, count: Int, mine: RsvpAnswer, actions: EventActions) {
    FilterChip(
        selected = mine == answer,
        onClick = { actions.onAnswer(if (mine == answer) RsvpAnswer.NONE else answer) },
        label = { Text("${stringResource(label)} $count") },
        modifier = Modifier.testTag("rsvp-${answer.name.lowercase()}"),
    )
}

@Composable
private fun AuthorRow(cancelled: Boolean, actions: EventActions, accent: Color) {
    if (cancelled || (actions.onEdit == null && actions.onCancel == null)) return
    Row {
        actions.onEdit?.let {
            TextButton(onClick = it, modifier = Modifier.testTag("event-edit")) {
                Text(stringResource(R.string.event_edit_short), color = accent)
            }
        }
        actions.onCancel?.let {
            TextButton(onClick = it, modifier = Modifier.testTag("event-cancel")) {
                Text(stringResource(R.string.event_cancel), color = accent)
            }
        }
    }
}
