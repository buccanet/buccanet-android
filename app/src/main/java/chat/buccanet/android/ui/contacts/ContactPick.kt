package chat.buccanet.android.ui.contacts

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import chat.buccanet.android.ui.AiLabel
import chat.buccanet.android.ui.Avatar
import chat.buccanet.android.ui.face
import chat.buccanet.android.ui.theme.Spacing
import uniffi.buccanet_ffi.Contact
import uniffi.buccanet_ffi.DeviceKind

/** The contacts whose name holds [query], in any case; all of them for an empty query. */
fun matching(contacts: List<Contact>, query: String): List<Contact> =
    contacts.filter { query.isBlank() || it.name.contains(query.trim(), ignoreCase = true) }

/** The avatar of a contact on offer. */
private val PickAvatar = 40.dp

/** A contact to pick: the whole row toggles, and the checkbox shows the state. */
@Composable
fun ContactPickRow(contact: Contact, checked: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Checkbox, onValueChange = { onToggle() })
            .padding(horizontal = Spacing.L, vertical = Spacing.S).testTag("pick-contact"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.M),
    ) {
        Avatar(contact.face(), PickAvatar)
        Row(
            Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.S),
        ) {
            Text(contact.name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            if (contact.kind == DeviceKind.AGENT) AiLabel()
        }
        Checkbox(checked, onCheckedChange = null)
    }
}

/** What a contact picker says when it has nobody to offer. */
@Composable
fun PickerNote(@StringRes text: Int) {
    Text(
        stringResource(text),
        Modifier.fillMaxWidth().padding(Spacing.XL),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}
