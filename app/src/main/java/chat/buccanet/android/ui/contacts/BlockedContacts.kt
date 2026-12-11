package chat.buccanet.android.ui.contacts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.ui.AiLabel
import chat.buccanet.android.ui.Avatar
import chat.buccanet.android.ui.face
import chat.buccanet.android.ui.theme.SectionTitle
import chat.buccanet.android.ui.theme.Spacing
import chat.buccanet.android.ui.theme.commandLabel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import uniffi.buccanet_ffi.Contact
import uniffi.buccanet_ffi.DeviceKind

/** The Blocked section under the contacts: each person blocked, with Unblock. */
fun LazyListScope.blockedItems(session: Session, blocked: List<Contact>, scope: CoroutineScope) {
    if (blocked.isEmpty()) return
    item(key = "blocked-header") { SectionTitle(stringResource(R.string.contacts_blocked_title)) }
    items(blocked, key = { "blocked-${it.personId}" }) { person -> BlockedRow(session, person, scope) }
}

@Composable
private fun BlockedRow(session: Session, person: Contact, scope: CoroutineScope) {
    val resources = LocalResources.current
    Row(
        Modifier.fillMaxWidth()
            .padding(start = Spacing.L, end = Spacing.S, top = Spacing.S, bottom = Spacing.S)
            .testTag("blocked-person"),
        horizontalArrangement = Arrangement.spacedBy(Spacing.M),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(person.face(), ContactAvatarSize)
        Column(Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.S),
            ) {
                Text(person.name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                if (person.kind == DeviceKind.AGENT) AiLabel()
            }
            Text(
                stringResource(R.string.contacts_blocked_note, person.name),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(
            onClick = { scope.launch { session.unblockPerson(person.personId, person.name, resources) } },
            modifier = Modifier.testTag("unblock"),
        ) { Text(commandLabel(stringResource(R.string.common_unblock))) }
    }
}
