package chat.buccanet.android.ui.contacts

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import chat.buccanet.android.Session
import chat.buccanet.android.ui.theme.commandLabel

/**
 * Asks before blocking a person and says what the core does: the person leaves the contacts until
 * unblocked, and the invitations it sends are deleted on arrival. Shared rooms and their messages stay.
 */
@Composable
fun BlockDialog(name: String, onBlock: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Block $name?") },
        text = {
            Text(
                "$name leaves your contacts until you unblock them from Contacts. " +
                    "Invitations from $name to rooms and direct chats are deleted on arrival. " +
                    "Rooms you share stay as they are. $name's messages there still show.",
            )
        },
        confirmButton = {
            TextButton(
                onClick = onBlock,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag("confirm-block"),
            ) { Text(commandLabel("Block")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(commandLabel("Cancel")) } },
    )
}

/** Blocks a person and tells what changed, or why it failed. */
suspend fun Session.blockPerson(personId: String, name: String) {
    runCatching { people.block(personId) }
        .onSuccess { notify("$name is blocked. Invitations from $name are deleted on arrival.") }
        .onFailure { fail(it) }
}

/** Unblocks a person and tells what changed, or why it failed. */
suspend fun Session.unblockPerson(personId: String, name: String) {
    runCatching { people.unblock(personId) }
        .onSuccess { notify("$name is unblocked. Their invitations reach you again.") }
        .onFailure { fail(it) }
}
