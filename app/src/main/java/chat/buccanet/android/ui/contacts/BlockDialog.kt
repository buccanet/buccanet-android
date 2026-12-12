package chat.buccanet.android.ui.contacts

import android.content.res.Resources
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.ui.theme.commandLabel

/**
 * Asks before blocking a person and says what the core does: the person leaves the contacts until
 * unblocked, and the invitations it sends are deleted on arrival. Shared rooms and their messages stay.
 */
@Composable
fun BlockDialog(name: String, onBlock: () -> Unit, onDismiss: () -> Unit, onReport: (() -> Unit)? = null) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.contacts_block_title, name)) },
        text = { Text(stringResource(R.string.contacts_block_body, name)) },
        confirmButton = {
            TextButton(
                onClick = onBlock,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag("confirm-block"),
            ) { Text(commandLabel(stringResource(R.string.common_block))) }
        },
        dismissButton = {
            Row {
                onReport?.let { report ->
                    TextButton(onClick = report, modifier = Modifier.testTag("block-report")) {
                        Text(commandLabel(stringResource(R.string.contacts_report)))
                    }
                }
                TextButton(onClick = onDismiss) { Text(commandLabel(stringResource(R.string.common_cancel))) }
            }
        },
    )
}

/** Blocks a person and tells what changed in the words of [resources], or why it failed. */
suspend fun Session.blockPerson(personId: String, name: String, resources: Resources) {
    runCatching { people.block(personId) }
        .onSuccess { notify(resources.getString(R.string.contacts_blocked_notice, name)) }
        .onFailure { fail(it) }
}

/** Unblocks a person and tells what changed in the words of [resources], or why it failed. */
suspend fun Session.unblockPerson(personId: String, name: String, resources: Resources) {
    runCatching { people.unblock(personId) }
        .onSuccess { notify(resources.getString(R.string.contacts_unblocked_notice, name)) }
        .onFailure { fail(it) }
}
