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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import chat.buccanet.android.Session
import chat.buccanet.android.ui.AiLabel
import chat.buccanet.android.ui.Avatar
import chat.buccanet.android.ui.face
import chat.buccanet.android.ui.theme.SectionTitle
import chat.buccanet.android.ui.theme.commandLabel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import uniffi.buccanet_ffi.Contact
import uniffi.buccanet_ffi.DeviceKind

/** The Blocked section under the contacts: each person blocked, with Unblock. */
fun LazyListScope.blockedItems(session: Session, blocked: List<Contact>, scope: CoroutineScope) {
    if (blocked.isEmpty()) return
    item(key = "blocked-header") { SectionTitle("Blocked") }
    items(blocked, key = { "blocked-${it.personId}" }) { person -> BlockedRow(session, person, scope) }
}

@Composable
private fun BlockedRow(session: Session, person: Contact, scope: CoroutineScope) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp).testTag("blocked-person"),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(person.face(), 44.dp)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(person.name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                if (person.kind == DeviceKind.AGENT) AiLabel()
            }
            Text(
                "Invitations from ${person.name} are deleted on arrival",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(
            onClick = { scope.launch { session.unblockPerson(person.personId, person.name) } },
            modifier = Modifier.testTag("unblock"),
        ) { Text(commandLabel("Unblock")) }
    }
}
