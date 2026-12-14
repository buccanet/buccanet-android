package chat.buccanet.android.ui.conversation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.ui.localTime
import chat.buccanet.android.ui.theme.Spacing
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.delay
import uniffi.buccanet_ffi.SearchHit

/** The pause in typing before the room's search runs. */
private const val SEARCH_PAUSE_MS = 200L

/**
 * Search inside a room, in place of its header: the field, where the shown match stands among them as "3 of 12", the
 * previous and next matches, and a date to jump to. Each step brings its message into view without reading the
 * whole history; closing leaves the conversation where it stands.
 */
@Composable
fun RoomSearchBar(session: Session, roomId: String, direct: Boolean, onClose: () -> Unit) {
    val query = rememberTextFieldState()
    var hits by remember { mutableStateOf(emptyList<SearchHit>()) }
    var at by remember { mutableIntStateOf(-1) }
    var dating by remember { mutableStateOf(false) }
    val words = query.text.toString().trim()
    // Back closes the search before it leaves the room.
    BackHandler(onBack = onClose)
    LaunchedEffect(words) {
        delay(SEARCH_PAUSE_MS)
        hits = if (words.isEmpty()) emptyList() else session.organizer.searchRoom(roomId, words)
        at = hits.lastIndex
    }
    LaunchedEffect(at, hits) {
        val hit = hits.getOrNull(at) ?: return@LaunchedEffect
        session.conversations.jumpTo(roomId, hit.message.id)
    }
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(
            Modifier.fillMaxWidth().windowInsetsPadding(TopAppBarDefaults.windowInsets)
                .padding(horizontal = Spacing.XS, vertical = Spacing.S).testTag("room-search"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) {
                Icon(painterResource(R.drawable.ic_back), stringResource(R.string.room_search_close))
            }
            TextField(
                state = query,
                modifier = Modifier.weight(1f).testTag("room-search-field"),
                placeholder = {
                    val hint = if (direct) R.string.chat_search_placeholder else R.string.room_search_placeholder
                    Text(stringResource(hint))
                },
                lineLimits = TextFieldLineLimits.SingleLine,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                ),
            )
            SearchSteps(hits.size, at, words.isNotEmpty(), onStep = { at = it })
            IconButton(onClick = { dating = true }, modifier = Modifier.testTag("room-search-date")) {
                Icon(painterResource(R.drawable.ic_event), stringResource(R.string.room_search_date))
            }
        }
    }
    if (dating) DateJump(session, roomId, onDone = { dating = false })
}

/** "3 of 12", then older and newer. Older goes up the conversation, as the list reads. */
@Composable
private fun SearchSteps(count: Int, at: Int, searched: Boolean, onStep: (Int) -> Unit) {
    if (!searched) return
    val words = if (count ==
        0
    ) {
        stringResource(R.string.room_search_none)
    } else {
        stringResource(R.string.room_search_of, at + 1, count)
    }
    Text(words, Modifier.testTag("room-search-count"), style = MaterialTheme.typography.labelLarge)
    IconButton(onClick = { onStep(at - 1) }, enabled = at > 0, modifier = Modifier.testTag("room-search-older")) {
        Icon(painterResource(R.drawable.ic_arrow_up), stringResource(R.string.room_search_older))
    }
    val newer = Modifier.testTag("room-search-newer")
    IconButton(onClick = { onStep(at + 1) }, enabled = at < count - 1, modifier = newer) {
        Icon(painterResource(R.drawable.ic_chevron_down), stringResource(R.string.room_search_newer))
    }
}

/**
 * The app's own date picker; the room jumps to the first message of the day chosen, or to the nearest one with a
 * notice that the day has none.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateJump(session: Session, roomId: String, onDone: () -> Unit) {
    val picker = rememberDatePickerState(selectableDates = PastDates)
    DatePickerDialog(
        onDismissRequest = onDone,
        confirmButton = {
            TextButton(
                onClick = {
                    val chosen = picker.selectedDateMillis
                    onDone()
                    if (chosen != null) session.launch { jumpToDay(session, roomId, chosen) }
                },
                modifier = Modifier.testTag("date-go"),
            ) { Text(stringResource(R.string.room_search_go)) }
        },
        dismissButton = { TextButton(onClick = onDone) { Text(stringResource(R.string.common_cancel)) } },
    ) { DatePicker(picker) }
}

@OptIn(ExperimentalMaterial3Api::class)
private object PastDates : androidx.compose.material3.SelectableDates {
    override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= System.currentTimeMillis()
}

/** Jumps to the message the core names for the start of a day, and says so when it falls on another day. */
private suspend fun jumpToDay(session: Session, roomId: String, utcDayMillis: Long) {
    val zone = ZoneId.systemDefault()
    val day = Instant.ofEpochMilli(utcDayMillis).atZone(ZoneOffset.UTC).toLocalDate()
    val start = day.atStartOfDay(zone).toInstant().toEpochMilli()
    val id = session.organizer.messageNear(roomId, start)
    if (id == null || !session.conversations.jumpTo(roomId, id)) {
        session.notify(R.string.room_search_date_none)
        return
    }
    val landed = session.conversations.timeline.value?.items?.firstOrNull { it.id == id }?.at
    val landedDay = landed?.let { runCatching { localTime(it, zone).toLocalDate() }.getOrNull() }
    if (landedDay != null && landedDay != day) session.notify(R.string.room_search_date_nearest)
}
