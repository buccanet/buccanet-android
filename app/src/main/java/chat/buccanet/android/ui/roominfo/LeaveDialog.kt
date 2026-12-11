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

/** What leaving a room does, said before it happens: no more messages, and its history goes from this phone. */
@Composable
fun LeaveDialog(name: String, onLeave: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.leave_title, name)) },
        text = { Text(stringResource(R.string.leave_body)) },
        confirmButton = {
            TextButton(onClick = onLeave, modifier = Modifier.testTag("leave-confirm")) {
                Text(stringResource(R.string.leave_confirm), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}
