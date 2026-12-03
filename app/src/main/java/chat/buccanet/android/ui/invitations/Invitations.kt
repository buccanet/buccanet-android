package chat.buccanet.android.ui.invitations

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import chat.buccanet.android.Session
import chat.buccanet.android.ui.Avatar
import kotlinx.coroutines.launch
import uniffi.buccanet_ffi.Invitation

/** What an invitation asks: a direct chat, or a room by its title. */
fun Invitation.describe(): String =
    if (direct) "$name invites you to a direct chat" else "$name invites you to ${title ?: "a room"}"

/** The invitations from people who aren't contacts yet, each waiting for Accept or Decline. */
fun LazyListScope.invitationItems(session: Session, invitations: List<Invitation>) {
    items(invitations, key = { it.letterId }) { invitation -> InvitationRow(session, invitation) }
}

@Composable
private fun InvitationRow(session: Session, invitation: Invitation) {
    val scope = rememberCoroutineScope()
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp).testTag("invitation"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(invitation.name, invitation.kind, 32.dp)
            Text(invitation.describe(), style = MaterialTheme.typography.bodyLarge)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { scope.launch { runCatching { session.people.accept(invitation) }.onFailure { session.notify(it.message.orEmpty()) } } },
                modifier = Modifier.testTag("accept-invitation"),
            ) { Text("Accept") }
            OutlinedButton(
                onClick = { scope.launch { runCatching { session.people.decline(invitation) }.onFailure { session.notify(it.message.orEmpty()) } } },
                modifier = Modifier.testTag("decline-invitation"),
            ) { Text("Decline") }
        }
    }
}
