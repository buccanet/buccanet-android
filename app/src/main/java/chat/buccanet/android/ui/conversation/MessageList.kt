package chat.buccanet.android.ui.conversation

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import chat.buccanet.android.Timeline
import chat.buccanet.android.ui.DateWords
import chat.buccanet.android.ui.clockTime
import chat.buccanet.android.ui.dayLabel
import chat.buccanet.android.ui.rememberDateWords
import chat.buccanet.android.ui.rememberToday
import chat.buccanet.android.ui.theme.Buccanet
import chat.buccanet.android.ui.theme.Spacing
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import uniffi.buccanet_ffi.MemberInfo
import uniffi.buccanet_ffi.RoomInfo

/** The share of the width a bubble may take. */
private const val BUBBLE_SHARE = 0.78f

/** What the list draws a message with: the room's members, the day words and the person's name in Terminal. */
private class RowContext(
    val members: Map<String, MemberInfo>,
    val words: DateWords,
    val today: LocalDate,
    val zone: ZoneId,
    val myName: String,
)

/**
 * The conversation, newest at the bottom: the messages in runs under their day, the texts still on their way at the
 * end, then the agents at work. The list keys every row by its message id, so rows keep their place while pages of
 * older messages join at the top and new ones at the bottom.
 */
@Composable
fun MessageList(
    timeline: Timeline,
    room: RoomInfo,
    live: List<LiveMember>,
    view: ConversationView,
    modifier: Modifier,
) {
    val zone = remember { ZoneId.systemDefault() }
    val rows = remember(timeline.items, timeline.unreadFrom) { messageRows(timeline.items, zone, timeline.unreadFrom) }
    val list = rememberLazyListState()
    val follow = rememberListFollow(list, rows)
    LoadOlderNearTop(list, view.onOlder)
    OpenAtFirstUnread(list, timeline.loaded, rows, live.size)
    if (!timeline.loaded) return
    if (rows.isEmpty() && live.isEmpty()) {
        EmptyConversation(modifier.padding(top = view.top))
        return
    }
    val terminal = Buccanet.terminal
    val context = RowContext(
        members = remember(room.members) { room.members.associateBy { it.deviceId } },
        words = rememberDateWords(forceTwentyFour = terminal),
        today = rememberToday(zone),
        zone = zone,
        myName = view.myName,
    )
    Box(modifier) {
        Rows(list, rows, live, context, view)
        JumpToNewest(follow, Modifier.align(Alignment.BottomEnd).padding(Spacing.L))
    }
}

@Composable
private fun Rows(
    list: LazyListState,
    rows: List<MessageRow>,
    live: List<LiveMember>,
    context: RowContext,
    view: ConversationView,
) {
    val terminal = Buccanet.terminal
    val padding = PaddingValues(start = Spacing.M, end = Spacing.M, top = view.top + Spacing.S, bottom = Spacing.M)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val cap = maxWidth * BUBBLE_SHARE
        LazyColumn(
            Modifier.fillMaxSize(),
            state = list,
            reverseLayout = true,
            contentPadding = padding,
        ) {
            items(live, key = { "live-${it.deviceId}" }) {
                if (terminal) TerminalLiveLine(it) else EverydayLiveLine(it)
            }
            items(rows.size, key = { rows[rows.lastIndex - it].message.id }) { reversed ->
                MessageItem(rows[rows.lastIndex - reversed], context, cap, view.handlers)
            }
        }
    }
}

@Composable
private fun MessageItem(row: MessageRow, context: RowContext, cap: Dp, handlers: MessageHandlers) {
    val message = row.message
    val time = bubbleTime(message, clockTime(message.at, context.zone, context.words))
    Column {
        row.day?.let { DaySeparator(dayLabel(it, context.today, context.words)) }
        if (row.unreadStart) UnreadSeparator()
        MessageActions(message, handlers) {
            if (Buccanet.terminal) {
                TerminalMessage(row, time, context.myName, handlers)
            } else {
                EverydayMessage(row, message.authorFace(context.members), time, cap, handlers)
            }
        }
    }
}

/**
 * A room with unread messages opens with the unread separator near the top of the screen, so the person reads on
 * from where they stopped. Without unread messages it opens at the newest one.
 */
@Composable
private fun OpenAtFirstUnread(list: LazyListState, loaded: Boolean, rows: List<MessageRow>, liveRows: Int) {
    LaunchedEffect(loaded) {
        if (!loaded) return@LaunchedEffect
        val unread = rows.indexOfFirst { it.unreadStart }
        if (unread < 0) return@LaunchedEffect
        val index = liveRows + rows.lastIndex - unread
        list.scrollToItem(index)
        // The list lays the item out on the next frame; its height tells how far to lift it.
        snapshotFlow { list.layoutInfo.visibleItemsInfo.any { it.index == index } }.first { it }
        val info = list.layoutInfo
        val item = info.visibleItemsInfo.first { it.index == index }
        // Offsets run from the bottom in a list laid out bottom up. The list may already have stopped against its top.
        val free = info.viewportEndOffset - info.afterContentPadding - (item.offset + item.size)
        if (free > 0) list.scrollBy(-free.toFloat())
    }
}

/** What the conversation around the list gives it: the space over it, the person's name and what rows lead to. */
data class ConversationView(
    val top: Dp = 0.dp,
    val myName: String,
    val handlers: MessageHandlers,
    val onOlder: suspend () -> Unit,
)
