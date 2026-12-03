package chat.buccanet.android.ui.contacts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import kotlinx.coroutines.launch

/** Adds the person a contact link names. The person's card travels in the link's `#` fragment. */
@Composable
fun AddContactDialog(session: Session, initial: String, onDismiss: () -> Unit) {
    var link by remember { mutableStateOf(initial) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add a contact") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    link, { link = it }, label = { Text("Contact link") }, singleLine = true,
                    modifier = Modifier.testTag("contact-link"),
                )
                Text("A contact can message you, and their invitations open on their own.", style = MaterialTheme.typography.bodySmall)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            Button(onClick = {
                scope.launch {
                    runCatching { session.people.addContactLink(link.trim()) }.onSuccess { onDismiss() }.onFailure { error = it.message }
                }
            }, enabled = link.isNotBlank(), modifier = Modifier.testTag("add-contact")) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
