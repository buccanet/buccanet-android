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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import kotlinx.coroutines.delay
import chat.buccanet.android.Timeline
import chat.buccanet.android.ui.DateWords
import chat.buccanet.android.ui.TraceShown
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
    val bubbles: BubbleView,
    val focus: String?,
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
    ShowFocus(list, timeline, rows, live.size, view.onFocusShown)
    ReachMention(list, timeline.mention, view.onMentionReached)
    TraceShown("Buccanet room shown", timeline.roomId.takeIf { timeline.loaded })
    TraceShown("Buccanet text shown", timeline.outbox.lastOrNull()?.id)
    if (!timeline.loaded) return
    if (rows.isEmpty() && live.isEmpty()) {
        EmptyConversation(view.direct, modifier.padding(top = view.top))
        return
    }
    val terminal = Buccanet.terminal
    val context = RowContext(
        members = remember(room.members) { room.members.associateBy { it.deviceId } },
        words = rememberDateWords(forceTwentyFour = terminal),
        today = rememberToday(zone),
        zone = zone,
        myName = view.myName,
        bubbles = rememberBubbleView(room, view.handlers),
        focus = timeline.focus,
    )
    Box(modifier) {
        Rows(list, rows, live, context, view)
        Column(
            Modifier.align(Alignment.BottomEnd).padding(Spacing.L),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            timeline.mention?.let { MentionJump(onJump = { view.onMention(it) }) }
            JumpToNewest(follow, timeline.detached, view.onNewest)
        }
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
    val padding =
        PaddingValues(start = Spacing.M, end = Spacing.M, top = view.top + Spacing.S, bottom = view.bottom + Spacing.M)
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
                MessageItem(rows[rows.lastIndex - reversed], context, cap)
            }
        }
    }
}

@Composable
private fun MessageItem(row: MessageRow, context: RowContext, cap: Dp) {
    val message = row.message
    val time = bubbleTime(message, clockTime(message.at, context.zone, context.words))
    val bubbles = context.bubbles
    Column {
        row.day?.let { DaySeparator(dayLabel(it, context.today, context.words)) }
        if (row.unreadStart) UnreadSeparator()
        val event = message.system
        if (event != null) {
            SystemLine(event, time)
            return@Column
        }
        MessageGestures(message, bubbles.handlers, highlighted = message.id == context.focus) {
            when {
                Buccanet.terminal -> TerminalMessage(row, time, context.myName, bubbles)
                else -> EverydayMessage(row, message.authorFace(context.members), time, cap, bubbles)
            }
        }
    }
}

/** The text looks of a room's bubbles: names of its members open them, in the link colour of each side. */
@Composable
private fun rememberBubbleView(room: RoomInfo, handlers: MessageHandlers): BubbleView {
    val own = Buccanet.accents.onOwnBubble
    val theirs = MaterialTheme.colorScheme.primary
    return remember(room.members, handlers, own, theirs) {
        val members = room.members.map { Mentionable(it.name, it.deviceId) }
        BubbleView(
            handlers,
            own = TextLook(own, members, handlers::onMention),
            theirs = TextLook(theirs, members, handlers::onMention),
        )
    }
}

/**
 * Brings a message the person jumped to into the middle of the screen, then lets its highlight fade after a moment.
 */
@Composable
private fun ShowFocus(
    list: LazyListState,
    timeline: Timeline,
    rows: List<MessageRow>,
    liveRows: Int,
    onShown: () -> Unit,
) {
    val focus = timeline.focus ?: return
    LaunchedEffect(focus, timeline.loaded) {
        val at = rows.indexOfFirst { it.message.id == focus }
        if (at < 0) return@LaunchedEffect
        val index = liveRows + rows.lastIndex - at
        list.scrollToItem(index, -list.layoutInfo.viewportSize.height / 3)
        delay(FOCUS_MS)
        onShown()
    }
}

/** Lets the way to a message naming the person go once its row comes on screen. */
@Composable
private fun ReachMention(list: LazyListState, mention: String?, onReached: () -> Unit) {
    if (mention == null) return
    LaunchedEffect(mention) {
        snapshotFlow { list.layoutInfo.visibleItemsInfo.any { it.key == mention } }.first { it }
        onReached()
    }
}

/** The way to the next message that names the person and that they have not read. */
@Composable
private fun MentionJump(onJump: () -> Unit) {
    SmallFloatingActionButton(
        onClick = onJump,
        modifier = Modifier.padding(bottom = Spacing.S).testTag("jump-mention"),
        containerColor = Buccanet.accents.action,
        contentColor = Buccanet.accents.onAction,
    ) { Text("@", style = MaterialTheme.typography.titleMedium) }
}

/** How long a message reached by a jump stays highlighted. */
private const val FOCUS_MS = 1_600L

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

/**
 * What the conversation around the list gives it: the space over and under it, the person's name and what rows lead
 * to.
 */
data class ConversationView(
    val top: Dp = 0.dp,
    /** The space a notice takes over the list's foot, so the newest messages show above it. */
    val bottom: Dp = 0.dp,
    val myName: String,
    /** A direct chat, whose empty state has nobody to invite. */
    val direct: Boolean,
    val handlers: MessageHandlers,
    val onOlder: suspend () -> Unit,
    val onFocusShown: () -> Unit,
    val onNewest: suspend () -> Unit,
    val onMention: (String) -> Unit,
    val onMentionReached: () -> Unit,
)
