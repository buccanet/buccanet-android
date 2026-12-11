package chat.buccanet.android.ui.invitations

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.ui.Avatar
import chat.buccanet.android.ui.face
import chat.buccanet.android.ui.theme.ActionButton
import chat.buccanet.android.ui.theme.SecondaryButton
import chat.buccanet.android.ui.theme.Spacing
import kotlinx.coroutines.launch
import uniffi.buccanet_ffi.Invitation

/** The sender's avatar, whose width and gap also indent the buttons under the text. */
private val InvitationAvatarSize = 40.dp

/** What an invitation asks: a direct chat, or a room by its title. */
@Composable
private fun Invitation.describe(): String {
    val roomTitle = title
    return when {
        direct -> stringResource(R.string.invitations_direct, name)
        roomTitle != null -> stringResource(R.string.invitations_room, name, roomTitle)
        else -> stringResource(R.string.invitations_room_untitled, name)
    }
}

/** The invitations from people who aren't contacts yet, each waiting for Accept or Decline. */
fun LazyListScope.invitationItems(session: Session, invitations: List<Invitation>) {
    items(invitations, key = { it.letterId }) { invitation -> InvitationRow(session, invitation) }
}

/** One invitation: its sender and what it asks, then Accept and Decline. */
@Composable
private fun InvitationRow(session: Session, invitation: Invitation) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = Spacing.L, vertical = Spacing.M).testTag("invitation"),
        verticalArrangement = Arrangement.spacedBy(Spacing.S),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.M), verticalAlignment = Alignment.CenterVertically) {
            Avatar(invitation.face(), InvitationAvatarSize)
            Text(invitation.describe(), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        }
        InvitationActions(session, invitation, Modifier.padding(start = InvitationAvatarSize + Spacing.M))
    }
}

/** Shows Accept and Decline; each runs in a coroutine that reports its failure in the notice. */
@Composable
private fun InvitationActions(session: Session, invitation: Invitation, modifier: Modifier) {
    val scope = rememberCoroutineScope()
    fun act(action: suspend () -> Unit) {
        scope.launch { runCatching { action() }.onFailure { session.fail(it) } }
    }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(Spacing.S)) {
        ActionButton(
            onClick = { act { session.people.accept(invitation) } },
            modifier = Modifier.testTag("accept-invitation"),
        ) {
            Text(stringResource(R.string.common_accept))
        }
        SecondaryButton(
            onClick = { act { session.people.decline(invitation) } },
            modifier = Modifier.testTag("decline-invitation"),
        ) {
            Text(stringResource(R.string.common_decline))
        }
    }
}
