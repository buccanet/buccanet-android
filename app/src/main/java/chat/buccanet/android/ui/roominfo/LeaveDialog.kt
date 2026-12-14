package chat.buccanet.android.ui.roominfo

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import chat.buccanet.android.R
import uniffi.buccanet_ffi.RoomInfo

/** True for a group this device is the only member of: leaving it closes the room for good. */
fun RoomInfo.leavingCloses(): Boolean = peer == null && !devices && members.size <= 1

/**
 * What leaving a room does, said before it happens: no more messages, and its history goes from this phone. A group
 * the person is alone in is deleted, and the dialog says so.
 */
@Composable
fun LeaveDialog(room: RoomInfo, name: String, onLeave: () -> Unit, onDismiss: () -> Unit) {
    val body = if (room.leavingCloses()) R.string.leave_alone_body else R.string.leave_body
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.leave_title, name)) },
        text = { Text(stringResource(body)) },
        confirmButton = {
            TextButton(onClick = onLeave, modifier = Modifier.testTag("leave-confirm")) {
                Text(stringResource(R.string.leave_confirm), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}
