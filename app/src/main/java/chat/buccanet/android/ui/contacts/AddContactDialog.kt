package chat.buccanet.android.ui.contacts

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.res.stringResource
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.failureText
import chat.buccanet.android.ui.theme.ActionButton
import chat.buccanet.android.ui.theme.Spacing
import kotlinx.coroutines.launch

/** Adds the person a contact link names. The person's card travels in the link's `#` fragment. */
@Composable
fun AddContactDialog(session: Session, initial: String, onDismiss: () -> Unit) {
    var link by remember { mutableStateOf(initial) }
    var error by remember { mutableStateOf<Int?>(null) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.contacts_add_title)) },
        text = { AddContactForm(link, onLink = { link = it }, error) },
        confirmButton = {
            ActionButton(onClick = {
                scope.launch {
                    runCatching { session.people.addContactLink(link.trim()) }
                        .onSuccess { onDismiss() }
                        .onFailure { error = failureText(it) }
                }
            }, enabled = link.isNotBlank(), modifier = Modifier.testTag("add-contact")) {
                Text(stringResource(R.string.common_add))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}

/** The link field, what a contact may do, and why the last add failed. */
@Composable
private fun AddContactForm(link: String, onLink: (String) -> Unit, @StringRes error: Int?) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.S)) {
        OutlinedTextField(
            link,
            onLink,
            label = { Text(stringResource(R.string.contacts_link_label)) },
            singleLine = true,
            modifier = Modifier.testTag("contact-link"),
        )
        Text(
            stringResource(R.string.contacts_add_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
    }
}
