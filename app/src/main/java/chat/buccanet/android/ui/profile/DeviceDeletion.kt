package chat.buccanet.android.ui.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import chat.buccanet.android.Session
import chat.buccanet.android.failureText
import chat.buccanet.android.ui.theme.Buccanet
import chat.buccanet.android.ui.theme.commandLabel
import kotlinx.coroutines.launch

/** The deletion's progress: asking, running, and the failure of the last try. */
private class Deletion {
    var asking by mutableStateOf(false)
    var busy by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
}

/**
 * Delete this device, the profile's destructive action: a button in `error`, then a dialog that says what goes.
 * Once the core has deleted the device, the session erases the phone's copy and onboarding shows.
 */
@Composable
fun DeleteDeviceSection(session: Session) {
    val deletion = remember { Deletion() }
    val scope = rememberCoroutineScope()
    fun delete() {
        deletion.busy = true
        deletion.error = null
        scope.launch {
            runCatching { session.deleteThisDevice() }.onFailure {
                deletion.error = failureText(it)
                deletion.busy = false
            }
        }
    }
    Column(Modifier.fillMaxWidth().padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val error = MaterialTheme.colorScheme.error
        OutlinedButton(
            onClick = { deletion.asking = true },
            enabled = !deletion.busy,
            border = BorderStroke(1.dp, error),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = error),
            shape = if (Buccanet.terminal) MaterialTheme.shapes.small else ButtonDefaults.outlinedShape,
            modifier = Modifier.fillMaxWidth().testTag("delete-device"),
        ) {
            if (deletion.busy) CircularProgressIndicator(Modifier.size(18.dp), color = error, strokeWidth = 2.dp)
            else Text(commandLabel("Delete this device"))
        }
        deletion.error?.let { Text(it, color = error, style = MaterialTheme.typography.bodySmall) }
    }
    if (deletion.asking) {
        DeleteDeviceDialog(onDelete = { deletion.asking = false; delete() }, onDismiss = { deletion.asking = false })
    }
}

/** Says plainly what deleting this device does before it happens. */
@Composable
private fun DeleteDeviceDialog(onDelete: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete this device?") },
        text = {
            Text(
                "This phone leaves every room and direct chat, and the relay deletes what it holds for this device. " +
                    "Your keys, rooms and messages on this phone are erased. Your other devices keep working. " +
                    "When this is your only device, your contacts and friend names go with it. " +
                    "A deleted device can't be restored.",
            )
        },
        confirmButton = {
            TextButton(
                onClick = onDelete,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag("confirm-delete-device"),
            ) { Text(commandLabel("Delete")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(commandLabel("Cancel")) } },
    )
}
