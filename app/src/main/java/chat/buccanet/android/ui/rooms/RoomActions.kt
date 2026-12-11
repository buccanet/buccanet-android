package chat.buccanet.android.ui.rooms

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import chat.buccanet.android.R
import chat.buccanet.android.ui.theme.Spacing
import uniffi.buccanet_ffi.RoomInfo

/** What a room row's swipes and menu do; the room list carries them out through the organizer. */
class RoomActions(
    val onPin: (RoomInfo) -> Unit,
    val onArchive: (RoomInfo) -> Unit,
    val onReadState: (RoomInfo) -> Unit,
    val onLock: (RoomInfo) -> Unit,
    val onNotifications: (RoomInfo) -> Unit,
    val onLists: (RoomInfo) -> Unit,
    val onLeave: (RoomInfo) -> Unit,
)

/**
 * A room row that swipes: to the right pins or unpins it, to the left archives or unarchives it. The row springs back
 * once the action ran, so it never leaves the list by a swipe alone.
 */
@Composable
fun SwipeableRoom(room: RoomInfo, actions: RoomActions, content: @Composable () -> Unit) {
    val state = rememberSwipeToDismissBoxState()
    val scope = rememberCoroutineScope()
    SwipeToDismissBox(
        state,
        backgroundContent = { SwipeBackground(room, state.dismissDirection) },
        onDismiss = { direction ->
            when (direction) {
                SwipeToDismissBoxValue.StartToEnd -> actions.onPin(room)
                SwipeToDismissBoxValue.EndToStart -> actions.onArchive(room)
                SwipeToDismissBoxValue.Settled -> Unit
            }
            scope.launch { state.reset() }
        },
    ) { content() }
}

@Composable
private fun SwipeBackground(room: RoomInfo, direction: SwipeToDismissBoxValue) {
    val colors = MaterialTheme.colorScheme
    val (icon, label, fill) = when (direction) {
        SwipeToDismissBoxValue.StartToEnd -> Triple(
            R.drawable.ic_pin,
            if (room.pinnedAtMs != null) R.string.room_unpin else R.string.room_pin,
            colors.secondaryContainer,
        )

        SwipeToDismissBoxValue.EndToStart -> Triple(
            if (room.archived) R.drawable.ic_unarchive else R.drawable.ic_archive,
            if (room.archived) R.string.room_unarchive else R.string.room_archive,
            colors.tertiaryContainer,
        )

        SwipeToDismissBoxValue.Settled -> return
    }
    val end = direction == SwipeToDismissBoxValue.EndToStart
    Box(
        Modifier.fillMaxSize().background(fill).padding(horizontal = Spacing.XL),
        contentAlignment = if (end) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.S)) {
            Icon(painterResource(icon), null)
            Text(stringResource(label), style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** A room's long press menu: reversible actions first, then the lock and Leave apart under a rule. */
@Composable
fun RoomMenu(room: RoomInfo, expanded: Boolean, actions: RoomActions, onDismiss: () -> Unit) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        val pick = { action: (RoomInfo) -> Unit ->
            {
                onDismiss()
                action(room)
            }
        }
        val pinned = room.pinnedAtMs != null
        Item(R.drawable.ic_pin, if (pinned) R.string.room_unpin else R.string.room_pin, "room-pin", pick(actions.onPin))
        Item(
            if (room.archived) R.drawable.ic_unarchive else R.drawable.ic_archive,
            if (room.archived) R.string.room_unarchive else R.string.room_archive,
            "room-archive",
            pick(actions.onArchive),
        )
        val read = if (room.waiting) R.string.room_mark_read else R.string.room_mark_unread
        Item(R.drawable.ic_mark_unread, read, "room-read-state", pick(actions.onReadState))
        Item(R.drawable.ic_muted, R.string.room_notifications, "room-notifications", pick(actions.onNotifications))
        Item(R.drawable.ic_label, R.string.room_lists, "room-lists", pick(actions.onLists))
        HorizontalDivider()
        Item(
            R.drawable.ic_lock,
            if (room.locked) R.string.room_unlock else R.string.room_lock,
            "room-lock",
            pick(actions.onLock),
        )
        Item(R.drawable.ic_leave, R.string.leave_room, "room-leave", pick(actions.onLeave))
    }
}

@Composable
private fun Item(@DrawableRes icon: Int, @StringRes label: Int, tag: String, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(stringResource(label)) },
        leadingIcon = { Icon(painterResource(icon), null) },
        onClick = onClick,
        modifier = Modifier.testTag(tag),
    )
}
