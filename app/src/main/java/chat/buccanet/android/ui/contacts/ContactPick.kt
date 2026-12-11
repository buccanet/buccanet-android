package chat.buccanet.android.ui.contacts

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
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

/** How faint a contact that cannot be invited yet looks. */
private const val UNREACHABLE_ALPHA = 0.45f

/**
 * A contact to pick: the whole row toggles, and the checkbox shows the state. A contact without a mailbox yet cannot be
 * invited, so its row is greyed out and says so.
 */
@Composable
fun ContactPickRow(contact: Contact, checked: Boolean, onToggle: () -> Unit) {
    val reachable = contact.invitable
    Row(
        Modifier.fillMaxWidth()
            .toggleable(checked, enabled = reachable, role = Role.Checkbox, onValueChange = { onToggle() })
            .alpha(if (reachable) 1f else UNREACHABLE_ALPHA)
            .padding(horizontal = Spacing.L, vertical = Spacing.S).testTag("pick-contact"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.M),
    ) {
        Avatar(contact.face(), PickAvatar)
        Column(Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.S),
            ) {
                Text(contact.name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                if (contact.kind == DeviceKind.AGENT) AiLabel()
            }
            if (!reachable) {
                Text(
                    stringResource(R.string.members_not_reachable),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Checkbox(checked, onCheckedChange = null, enabled = reachable)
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
