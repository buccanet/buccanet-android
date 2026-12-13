package chat.buccanet.android.ui

import android.content.ClipData
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.res.stringResource
import chat.buccanet.android.R
import chat.buccanet.android.ui.theme.ActionButton
import chat.buccanet.android.ui.theme.JetBrainsMono
import chat.buccanet.android.ui.theme.Spacing
import kotlinx.coroutines.launch
import uniffi.buccanet_ffi.inviteMessage

/** Shows a room's invite link. Its `#` fragment holds the admins' request keys, so it travels whole. */
@Composable
fun InviteDialog(link: String, onDismiss: () -> Unit) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialogs_invite_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.S)) {
                Text(stringResource(R.string.dialogs_invite_detail))
                Text(
                    link,
                    fontFamily = JetBrainsMono,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.testTag("invite-link-text"),
                )
            }
        },
        confirmButton = {
            ActionButton(onClick = {
                val message = inviteMessage(link)
                scope.launch {
                    clipboard.setClipEntry(ClipData.newPlainText("Buccanet invite", message).toClipEntry())
                    onDismiss()
                }
            }) { Text(stringResource(R.string.dialogs_copy_invite)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_close)) } },
    )
}
