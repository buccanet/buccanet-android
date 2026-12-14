package chat.buccanet.android.ui

import androidx.compose.ui.semantics.selected
import androidx.compose.runtime.compositionLocalOf
import chat.buccanet.android.ui.conversation.LocalDirectChat
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.background
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import chat.buccanet.android.ui.rooms.RoomActions
import chat.buccanet.android.ui.rooms.RoomFilter
import chat.buccanet.android.ui.rooms.RoomMenu
import chat.buccanet.android.ui.rooms.SwipeableRoom
import chat.buccanet.android.ui.rooms.waiting
import uniffi.buccanet_ffi.NotificationLevel
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.SessionState
import chat.buccanet.android.ui.theme.Buccanet
import chat.buccanet.android.ui.theme.Spacing
import java.time.LocalDate
import java.time.ZoneId
import uniffi.buccanet_ffi.DeviceKind
import uniffi.buccanet_ffi.PendingJoin
import uniffi.buccanet_ffi.RoomInfo
import uniffi.buccanet_ffi.SharedKind

private val RowAvatar = 52.dp
private val MarkSize = 18.dp
private val UnreadDotSize = 12.dp

/**
 * Where the room list stands, kept by the screen that shows Home so it outlives a visit to a room. The list finds its
 * first row again by its key. [topKey] is the key of the row that led the list when it last showed.
 */
@Stable
class RoomListPosition {
    val list = LazyListState()
    var topKey: Any? = null

    /** The filter chosen under the search field. */
    var filter by mutableStateOf<RoomFilter>(RoomFilter.All)

    /** What the person types in the search field over the list. */
    val query = TextFieldState()

    /** The kind of message a search keeps to, chosen under the field; none searches everything. */
    var kind by mutableStateOf<SharedKind?>(null)
}

/**
 * A list read from its top stays at its top when a row arrives above the one that led: a room moving into first place
 * as one that just had a message does, an invitation, a join request, also while the person was in another room.
 * Further down, the list keeps the rows the person looks at.
 */
@Composable
fun KeepTopInView(position: RoomListPosition, topKey: Any) {
    val previous = position.topKey
    if (topKey == previous) return
    position.topKey = topKey
    val list = position.list
    // The side effect runs before the list lays the new order out, so it still reads where the person stood.
    SideEffect {
        val atTop = list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset == 0
        if (previous != null && atTop) list.requestScrollToItem(0)
    }
}

@Composable
fun WaitingDeviceRow(request: PendingJoin, onDevices: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onDevices)
            .padding(horizontal = Spacing.L, vertical = Spacing.M).testTag("device-waiting"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.L),
    ) {
        Icon(painterResource(R.drawable.ic_devices), null, tint = MaterialTheme.colorScheme.primary)
        Text(stringResource(R.string.rooms_device_waiting, request.name), style = MaterialTheme.typography.bodyLarge)
    }
}

/** Who a room row shows: the other person of a direct chat, or the room itself by its name. */
private fun RoomInfo.face(name: String): Face {
    val other = peer?.let { person -> members.firstOrNull { it.personId == person } }
    return other?.face() ?: Face(name, DeviceKind.HUMAN, roomId)
}

/** The room open beside the list when the window shows both, which its row marks as selected. */
val LocalShownRoom = compositionLocalOf<String?> { null }

/**
 * One room in the list: a tap opens it, a long press opens its menu, and a swipe pins or archives it. A pin marks a
 * pinned room, a crossed bell a quiet one, and a dot a room marked unread. The room open beside the list is selected.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RoomRow(state: SessionState, room: RoomInfo, onOpen: (String) -> Unit, actions: RoomActions) {
    val name = room.displayName() ?: stringResource(R.string.rooms_untitled)
    var menu by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val shown = LocalShownRoom.current == room.roomId
    val ground = if (shown) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.background
    SwipeableRoom(room, actions) {
        Box {
            Row(
                Modifier.fillMaxWidth().background(ground).semantics { selected = shown }.testTag("room")
                    .combinedClickable(
                        onClick = { onOpen(room.roomId) },
                        onLongClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            menu = true
                        },
                    )
                    .padding(horizontal = Spacing.L, vertical = Spacing.M),
                horizontalArrangement = Arrangement.spacedBy(Spacing.M),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Avatar(room.face(name), RowAvatar)
                RowText(state, room, name)
            }
            RoomMenu(room, menu, actions, onDismiss = { menu = false })
        }
    }
}

@Composable
private fun RowScope.RowText(state: SessionState, room: RoomInfo, name: String) {
    val zone = remember { ZoneId.systemDefault() }
    val dates = RowDates(rememberDateWords(forceTwentyFour = Buccanet.terminal), rememberToday(zone), zone)
    val unread = room.unread.toInt()
    val colors = MaterialTheme.colorScheme
    val line = Arrangement.spacedBy(Spacing.S)
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.XXS)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = line) {
            RowName(name, agents = room.members.any { it.kind == DeviceKind.AGENT }, Modifier.weight(1f))
            Text(
                rowTime(room, dates),
                style = MaterialTheme.typography.labelMedium,
                color = if (room.waiting) colors.primary else colors.onSurfaceVariant,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = line) {
            CompositionLocalProvider(LocalDirectChat provides (room.peer != null)) {
                RoomPreview(room, Modifier.weight(1f))
            }
            RowMarks(room)
            if (room.unreadMentions > 0u) MentionBadge()
            if (unread > 0) {
                UnreadBadge(unread)
            } else if (room.markedUnread) {
                UnreadDot()
            }
        }
    }
}

/**
 * The small marks of a row: a crossed bell for a room that notifies nothing, a muted @ for one that notifies mentions
 * only, apart from the accent @ of unread mentions, and a pin.
 */
@Composable
private fun RowMarks(room: RoomInfo) {
    val tint = MaterialTheme.colorScheme.onSurfaceVariant
    when (room.notifications) {
        NotificationLevel.OFF -> Mark(R.drawable.ic_muted, R.string.room_mark_muted, tint, "room-muted")
        NotificationLevel.MENTIONS -> MentionsOnlyMark(tint)
        else -> Unit
    }
    if (room.pinnedAtMs != null) Mark(R.drawable.ic_pin, R.string.room_mark_pinned, tint, "room-pinned")
}

@Composable
private fun Mark(@DrawableRes icon: Int, @StringRes label: Int, tint: Color, tag: String) {
    Icon(painterResource(icon), stringResource(label), Modifier.size(MarkSize).testTag(tag), tint = tint)
}

/** A room that notifies mentions only: an @ in the muted colour of the bell, read as "mentions only". */
@Composable
private fun MentionsOnlyMark(tint: Color) {
    val label = stringResource(R.string.room_mark_mentions_only)
    Text(
        "@",
        Modifier.semantics { contentDescription = label }.testTag("room-mentions-only"),
        style = MaterialTheme.typography.labelLarge,
        color = tint,
    )
}

/** Someone named the person, or everyone, or answered them, in messages not read yet. */
@Composable
private fun MentionBadge() {
    val label = stringResource(R.string.room_mark_mention)
    Text(
        "@",
        Modifier.background(Buccanet.accents.action, CircleShape).padding(
            horizontal = Spacing.S,
            vertical = Spacing.XXS,
        )
            .semantics { contentDescription = label }.testTag("mention-badge"),
        style = MaterialTheme.typography.labelMedium,
        color = Buccanet.accents.onAction,
    )
}

/** A room the person marked unread, with no new message: a dot where the count would be. */
@Composable
private fun UnreadDot() {
    val label = stringResource(R.string.room_mark_unread_dot)
    Box(
        Modifier.size(UnreadDotSize).background(Buccanet.accents.action, CircleShape)
            .semantics { contentDescription = label }.testTag("unread-dot"),
    )
}

/** The room's name, which takes the width first, and the AI label of a room with agents. */
@Composable
private fun RowName(name: String, agents: Boolean, modifier: Modifier) {
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.S),
    ) {
        Text(
            name,
            Modifier.weight(1f, fill = false),
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (agents) AiLabel()
    }
}

/** The count of messages from others since the person last read the room. Its width follows the digits. */
@Composable
private fun UnreadBadge(count: Int) {
    val accents = Buccanet.accents
    val label = if (count > 99) "99+" else "$count"
    if (Buccanet.terminal) {
        Text("[$label]", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        return
    }
    Text(
        label,
        Modifier.background(accents.action, CircleShape).defaultMinSize(minWidth = 22.dp)
            .padding(horizontal = Spacing.S, vertical = Spacing.XXS).testTag("unread-badge"),
        style = MaterialTheme.typography.labelMedium,
        color = accents.onAction,
        textAlign = TextAlign.Center,
    )
}

/** The phone's date words, today and its zone, which every row's time reads. */
class RowDates(val words: DateWords, val today: LocalDate, val zone: ZoneId)

/** When the room last had a message, or was created or joined, as the list writes it. */
private fun rowTime(room: RoomInfo, dates: RowDates): String {
    val last = room.lastMessage
    if (last == null && room.lastActivityMs == 0UL) return ""
    val at = last?.let { localTime(it.at, dates.zone) } ?: localTime(room.lastActivityMs.toLong(), dates.zone)
    return listTime(at, dates.today, dates.words)
}
