package chat.buccanet.android.ui.gatherings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import chat.buccanet.android.R
import chat.buccanet.android.ui.conversation.SheetInsets
import chat.buccanet.android.ui.conversation.SheetTitle
import chat.buccanet.android.ui.theme.ActionButton
import chat.buccanet.android.ui.theme.Spacing
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import uniffi.buccanet_ffi.EventInfo

/** A description takes up to four lines before it scrolls. */
private val Paragraph = TextFieldLineLimits.MultiLine(maxHeightInLines = 4)

/** An instant as the event carries it: RFC 3339 with the person's offset. */
fun rfc3339(time: ZonedDateTime): String = time.toOffsetDateTime().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)

/** An event's instant in the person's zone, or null when it does not read. */
fun zoned(at: String, zone: ZoneId = ZoneId.systemDefault()): ZonedDateTime? =
    runCatching { java.time.OffsetDateTime.parse(at).atZoneSameInstant(zone) }.getOrNull()

/** Which of the event's times a picker is choosing. */
private enum class Picking { START_DATE, START_TIME, END_DATE, END_TIME }

/**
 * A new event, or an event the person edits: its title, its start and an optional end chosen with the app's own date
 * and time pickers, a place and a description. The end never comes before the start.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventComposer(editing: EventInfo?, onSend: (EventInfo) -> Unit, onDismiss: () -> Unit) {
    val zone = remember { ZoneId.systemDefault() }
    val title = rememberTextFieldState(editing?.title.orEmpty())
    val place = rememberTextFieldState(editing?.location.orEmpty())
    val about = rememberTextFieldState(editing?.description.orEmpty())
    var start by remember { mutableStateOf(editing?.startsAt?.let { zoned(it, zone) } ?: nextHour(zone)) }
    var end by remember { mutableStateOf(editing?.endsAt?.let { zoned(it, zone) }) }
    var picking by remember { mutableStateOf<Picking?>(null) }
    val endsBefore = end?.isBefore(start) == true
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        contentWindowInsets = { SheetInsets },
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(bottom = Spacing.L).testTag("event-composer"),
            verticalArrangement = Arrangement.spacedBy(Spacing.S),
        ) {
            SheetTitle(stringResource(if (editing == null) R.string.event_new else R.string.event_edit))
            Line(title, R.string.event_title, "event-title")
            TimeRow(
                R.string.event_starts,
                start,
                "event-start",
                onDate = { picking = Picking.START_DATE },
                onTime = { picking = Picking.START_TIME },
            )
            TimeRow(
                R.string.event_ends,
                end,
                "event-end",
                onDate = { picking = Picking.END_DATE },
                onTime = { picking = Picking.END_TIME },
            )
            if (endsBefore) {
                Text(
                    stringResource(R.string.event_end_before),
                    Modifier.padding(horizontal = Spacing.L),
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Line(place, R.string.event_place, "event-place")
            Line(about, R.string.event_about, "event-about", single = false)
            ActionButton(
                onClick = {
                    val info =
                        EventInfo(
                            title.text.toString().trim(),
                            rfc3339(start),
                            end?.let(::rfc3339),
                            place.text.toString().trim().ifEmpty { null },
                            about.text.toString().trim().ifEmpty { null },
                            cancelled = false,
                        )
                    onSend(info)
                },
                enabled = title.text.isNotBlank() && !endsBefore,
                modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.L).testTag("event-send"),
            ) { Text(stringResource(if (editing == null) R.string.event_send else R.string.event_save)) }
        }
    }
    picking?.let { which ->
        val base = if (which == Picking.START_DATE || which == Picking.START_TIME) start else end ?: start.plusHours(1)
        TimeDialog(which, base, onDismiss = { picking = null }) { chosen ->
            picking = null
            if (which == Picking.START_DATE || which == Picking.START_TIME) start = chosen else end = chosen
        }
    }
}

/** The next full hour, a start most events take. */
private fun nextHour(zone: ZoneId): ZonedDateTime =
    ZonedDateTime.now(zone).plusHours(1).withMinute(0).withSecond(0).withNano(0)

@Composable
private fun Line(
    state: androidx.compose.foundation.text.input.TextFieldState,
    label: Int,
    tag: String,
    single: Boolean = true,
) {
    OutlinedTextField(
        state = state,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.L).testTag(tag),
        label = { Text(stringResource(label)) },
        lineLimits = if (single) TextFieldLineLimits.SingleLine else Paragraph,
    )
}

@Composable
private fun TimeRow(label: Int, time: ZonedDateTime?, tag: String, onDate: () -> Unit, onTime: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Spacing.L),
        horizontalArrangement = Arrangement.spacedBy(Spacing.S),
    ) {
        Text(stringResource(label), Modifier.weight(1f).padding(top = Spacing.S))
        OutlinedButton(onClick = onDate, modifier = Modifier.testTag("$tag-date")) {
            Text(
                time?.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
                    ?: stringResource(R.string.event_no_end),
            )
        }
        OutlinedButton(
            onClick = onTime,
            enabled = time != null || label == R.string.event_ends,
            modifier = Modifier.testTag("$tag-time"),
        ) {
            Text(time?.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)) ?: "··:··")
        }
    }
}

/** The app's own date or time picker for one of the event's times. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(which: Picking, base: ZonedDateTime, onDismiss: () -> Unit, onChosen: (ZonedDateTime) -> Unit) {
    if (which == Picking.START_DATE || which == Picking.END_DATE) {
        val state =
            rememberDatePickerState(
                initialSelectedDateMillis = base.toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            )
        DatePickerDialog(
            onDismissRequest = onDismiss,
            confirmButton = {
                TextButton(onClick = {
                    val day =
                        state.selectedDateMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                            ?: base.toLocalDate()
                    onChosen(LocalDateTime.of(day, base.toLocalTime()).atZone(base.zone))
                }, modifier = Modifier.testTag("date-ok")) { Text(stringResource(R.string.common_done)) }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
        ) { DatePicker(state) }
        return
    }
    val state = rememberTimePickerState(base.hour, base.minute)
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { TimePicker(state) },
        confirmButton = {
            TextButton(
                onClick = { onChosen(base.withHour(state.hour).withMinute(state.minute)) },
                modifier = Modifier.testTag("time-ok"),
            ) {
                Text(stringResource(R.string.common_done))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}
