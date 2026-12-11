package chat.buccanet.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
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
import chat.buccanet.android.Session
import chat.buccanet.android.SessionState
import chat.buccanet.android.ui.invitations.invitationItems
import chat.buccanet.android.ui.theme.Buccanet
import chat.buccanet.android.ui.theme.SectionTitle
import chat.buccanet.android.ui.theme.Spacing
import java.time.LocalDate
import java.time.ZoneId
import uniffi.buccanet_ffi.DeviceKind
import uniffi.buccanet_ffi.PendingJoin
import uniffi.buccanet_ffi.RoomInfo

private val RowAvatar = 52.dp

/** The space under the last row, kept free of the New room button. */
private val UnderFab = 96.dp

/**
 * The rooms of this device, below the devices, the people waiting to join and the invitations that need an answer.
 * [position] lives with the screen that shows Home, so coming back from a room returns to the same row: the list finds
 * its first row again by the room's id, wherever the room moved.
 */
@Composable
fun RoomsPane(session: Session, position: RoomListPosition, onOpen: (String) -> Unit, onDevices: () -> Unit) {
    val state by session.state.collectAsState()
    val waitingDevices = state.pending.filter { it.code != null }
    val joins = state.joinCards()
    if (state.rooms.isEmpty() && state.invitations.isEmpty() && waitingDevices.isEmpty() && joins.isEmpty()) {
        NoRooms()
        return
    }
    val sections = waitingDevices.isNotEmpty() || state.invitations.isNotEmpty() || joins.isNotEmpty()
    val zone = remember { ZoneId.systemDefault() }
    val dates = RowDates(rememberDateWords(forceTwentyFour = Buccanet.terminal), rememberToday(zone), zone)
    KeepTopInView(position, state.rooms.firstOrNull()?.roomId)
    val invitationsTitle = stringResource(R.string.rooms_invitations)
    val chatsTitle = stringResource(R.string.rooms_chats)
    LazyColumn(state = position.list, contentPadding = PaddingValues(bottom = UnderFab)) {
        items(waitingDevices, key = { it.requestId }) { request -> WaitingDeviceRow(request, onDevices) }
        joinRequestItems(session, state)
        if (state.invitations.isNotEmpty()) item(key = "invitations-header") { SectionTitle(invitationsTitle) }
        invitationItems(session, state.invitations)
        if (sections && state.rooms.isNotEmpty()) item(key = "chats-header") { SectionTitle(chatsTitle) }
        items(state.rooms, key = { it.roomId }) { room -> RoomRow(state, room, dates, onOpen) }
    }
}

/**
 * Where the room list stands, kept by the screen that shows Home so it outlives a visit to a room. The list finds its
 * first row again by the room's id. [firstRoom] is the room that led the list when it last showed.
 */
@Stable
class RoomListPosition {
    val list = LazyListState()
    var firstRoom: String? = null
}

/**
 * A list read from its top stays at its top when a room moves up into first place, as a room that just had a message
 * does, also while the person was in another room. Further down, the list keeps the rows the person looks at.
 */
@Composable
private fun KeepTopInView(position: RoomListPosition, firstRoom: String?) {
    val previous = position.firstRoom
    if (firstRoom == previous) return
    position.firstRoom = firstRoom
    val list = position.list
    // The side effect runs before the list lays the new order out, so it still reads where the person stood.
    SideEffect {
        val atTop = list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset == 0
        if (previous != null && atTop) list.requestScrollToItem(0)
    }
}

@Composable
private fun NoRooms() {
    Column(
        Modifier.fillMaxSize().padding(Spacing.XXL),
        verticalArrangement = Arrangement.spacedBy(Spacing.M, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(R.string.rooms_empty_title),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.rooms_empty_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun WaitingDeviceRow(request: PendingJoin, onDevices: () -> Unit) {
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

@Composable
private fun RoomRow(state: SessionState, room: RoomInfo, dates: RowDates, onOpen: (String) -> Unit) {
    val name = room.displayName(state.contacts) ?: stringResource(R.string.rooms_untitled)
    val unread = room.unread.toInt()
    Row(
        Modifier.fillMaxWidth().testTag("room").clickable { onOpen(room.roomId) }
            .padding(horizontal = Spacing.L, vertical = Spacing.M),
        horizontalArrangement = Arrangement.spacedBy(Spacing.M),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(room.face(name), RowAvatar)
        val colors = MaterialTheme.colorScheme
        val line = Arrangement.spacedBy(Spacing.S)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.XXS)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = line) {
                RowName(name, agents = room.members.any { it.kind == DeviceKind.AGENT }, Modifier.weight(1f))
                Text(
                    rowTime(room, dates),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (unread > 0) colors.primary else colors.onSurfaceVariant,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = line) {
                RoomPreview(room, Modifier.weight(1f))
                if (unread > 0) UnreadBadge(unread)
            }
        }
    }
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
