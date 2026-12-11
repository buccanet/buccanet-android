package chat.buccanet.android.ui.rooms

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.SessionState
import chat.buccanet.android.ui.conversation.RoomNotifications
import chat.buccanet.android.ui.displayName
import chat.buccanet.android.ui.lock.Unlocker
import chat.buccanet.android.ui.roominfo.LeaveDialog
import chat.buccanet.android.ui.lock.rememberUnlocker
import uniffi.buccanet_ffi.ChatList
import uniffi.buccanet_ffi.RoomInfo

/** The dialog a room's action opened, one at a time. */
sealed interface RoomDialog {
    class Lists(val room: RoomInfo) : RoomDialog
    class Notifications(val roomId: String) : RoomDialog
    class EditList(val list: ChatList) : RoomDialog
    data object NewList : RoomDialog
    class Leave(val room: RoomInfo) : RoomDialog
}

/**
 * What the room list's swipes, menus and chips do. Pinning, archiving, the read state and the lists change at once on
 * every device of the person; turning a lock off asks the phone's own unlock first.
 */
@Stable
class RoomHandling(private val session: Session, private val unlocker: Unlocker) {
    var dialog by mutableStateOf<RoomDialog?>(null)

    private val organizer get() = session.organizer

    val actions = RoomActions(
        onPin = { room -> session.launch { organizer.pin(room.roomId, room.pinnedAtMs == null) } },
        onArchive = { room -> session.launch { organizer.archive(room.roomId, !room.archived) } },
        onReadState = { room -> session.launch { toggleRead(room) } },
        onLock = { room -> session.launch { toggleLock(room) } },
        onNotifications = { room -> dialog = RoomDialog.Notifications(room.roomId) },
        onLists = { room -> dialog = RoomDialog.Lists(room) },
        onLeave = { room -> dialog = RoomDialog.Leave(room) },
    )

    /** Mark as read clears the reminder and reads the room to its newest message; Mark as unread sets the reminder. */
    private suspend fun toggleRead(room: RoomInfo) {
        if (!room.waiting) {
            organizer.markUnread(room.roomId, true)
            return
        }
        if (room.markedUnread) organizer.markUnread(room.roomId, false)
        session.markRead(room.roomId)
    }

    /** Locking needs the phone's own unlock to be set; unlocking asks for it first. */
    private suspend fun toggleLock(room: RoomInfo) {
        if (!unlocker.available()) {
            session.notify(R.string.lock_needs_screen_lock)
            return
        }
        if (room.locked && !unlocker.confirm()) return
        organizer.lock(room.roomId, !room.locked)
    }

    fun newList() {
        dialog = RoomDialog.NewList
    }

    fun editList(list: ChatList) {
        dialog = RoomDialog.EditList(list)
    }
}

@Composable
fun rememberRoomHandling(session: Session): RoomHandling {
    val unlocker = rememberUnlocker()
    return remember(session, unlocker) { RoomHandling(session, unlocker) }
}

/** The dialog of a room's action, over the list. */
@Composable
fun RoomHandlingDialogs(session: Session, state: SessionState, handling: RoomHandling) {
    val close = { handling.dialog = null }
    val organizer = session.organizer
    when (val dialog = handling.dialog) {
        is RoomDialog.Lists -> RoomListsDialog(
            state.lists,
            dialog.room.lists,
            onCreate = { name -> session.launch { organizer.createList(name) } },
            onSave = { ids ->
                close()
                session.launch { organizer.setLists(dialog.room.roomId, ids) }
            },
            onDismiss = close,
        )

        is RoomDialog.Notifications -> NotificationsDialog(session, state, dialog.roomId, close)

        is RoomDialog.EditList -> EditListDialog(
            dialog.list,
            onRename = { name ->
                close()
                session.launch { organizer.renameList(dialog.list.id, name) }
            },
            onDelete = {
                close()
                session.launch { organizer.deleteList(dialog.list.id) }
            },
            onDismiss = close,
        )

        RoomDialog.NewList -> RoomListsDialog(
            state.lists,
            emptyList(),
            onCreate = { name -> session.launch { organizer.createList(name) } },
            onSave = { close() },
            onDismiss = close,
        )

        is RoomDialog.Leave -> LeaveDialog(
            dialog.room.displayName(state.contacts) ?: stringResource(R.string.rooms_untitled),
            onLeave = {
                close()
                session.launch { session.gatherings.leave(dialog.room.roomId) }
            },
            onDismiss = close,
        )

        null -> Unit
    }
}

/** How often a room notifies, from its row's menu: the same choices as in the room's sheet. */
@Composable
private fun NotificationsDialog(session: Session, state: SessionState, roomId: String, onDismiss: () -> Unit) {
    val room = state.rooms.firstOrNull { it.roomId == roomId } ?: return
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { RoomNotifications(session, room) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_done)) } },
    )
}
