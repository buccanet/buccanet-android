package chat.buccanet.android.ui.conversation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import chat.buccanet.android.SessionState
import chat.buccanet.android.ui.dayLabel
import chat.buccanet.android.ui.theme.Buccanet
import chat.buccanet.android.ui.theme.presetCase
import java.time.LocalDate
import java.time.ZoneId
import uniffi.buccanet_ffi.ChatMessage
import uniffi.buccanet_ffi.RoomInfo

/** The foot of a text still on its way: no time yet. */
private val SendingMeta = BubbleMeta("", Delivery.SENDING)

/** What the conversation shows around its messages: the texts on their way, and what a message's report opens. */
class ListExtras(val outgoing: List<Outgoing>, val onReport: (ChatMessage) -> Unit)

/**
 * The conversation, newest at the bottom: the messages in runs under their day, then the texts
 * still on their way, then the agents at work and the people typing.
 */
@Composable
fun MessageList(state: SessionState, room: RoomInfo, extras: ListExtras, modifier: Modifier, top: Dp = 0.dp) {
    val outgoing = extras.outgoing
    val messages = state.messages[room.roomId].orEmpty()
    val zone = remember { ZoneId.systemDefault() }
    val rows = remember(messages) { messageRows(messages, zone) }
    val mine = remember(room.members, state.myDeviceId) { myDevices(room, state.myDeviceId) }
    val members = remember(room.members) { room.members.associateBy { it.deviceId } }
    val activity = state.activity[room.roomId].orEmpty()
    val readUpTo = readByOthers(activity, mine)
    val live = liveMembers(room, activity, mine)
    val list = rememberLazyListState()
    LaunchedEffect(messages.size, outgoing.size) { list.animateScrollToItem(0) }
    if (rows.isEmpty() && outgoing.isEmpty()) {
        EmptyConversation(modifier.padding(top = top))
        return
    }
    val today = LocalDate.now(zone)
    val terminal = Buccanet.terminal
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val cap = maxWidth * 0.78f
        LazyColumn(
            Modifier.fillMaxSize(),
            state = list,
            reverseLayout = true,
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = top + 8.dp, bottom = 10.dp),
        ) {
            items(live, key = { "live-${it.deviceId}" }) {
                if (terminal) TerminalLiveLine(it) else EverydayLiveLine(it)
            }
            items(outgoing.asReversed(), key = { it.id }) { sending ->
                if (terminal) TerminalSending(sending.text, state.myName)
                else OwnBubble(sending.text, SendingMeta, lastInRun = true, cap = cap, Modifier.padding(top = 2.dp))
            }
            items(rows.size, key = { rows[rows.lastIndex - it].message.seq.toLong() }) { reversed ->
                val row = rows[rows.lastIndex - reversed]
                val message = row.message
                Column {
                    row.day?.let { DaySeparator(dayLabel(it, today)) }
                    MessageActions(!message.own && !message.unreadable, onReport = { extras.onReport(message) }) {
                        if (terminal) TerminalMessage(row, readUpTo, state.myName)
                        else EverydayMessage(row, message.authorFace(members), readUpTo, cap)
                    }
                }
            }
        }
    }
}

@Composable
private fun DaySeparator(label: String) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            presetCase(label),
            Modifier.padding(horizontal = 14.dp).semantics { heading() },
            style = MaterialTheme.typography.labelLarge,
            color = muted,
        )
        HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun EmptyConversation(modifier: Modifier) {
    Column(
        modifier.fillMaxWidth().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("No messages yet", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(
            "Write the first one below. The + button makes an invite link for people and agents.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
