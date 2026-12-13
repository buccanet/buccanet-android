package chat.buccanet.android.ui.roominfo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.ui.inviteDay
import chat.buccanet.android.ui.theme.JetBrainsMono
import chat.buccanet.android.ui.theme.SectionTitle
import chat.buccanet.android.ui.theme.Spacing
import uniffi.buccanet_ffi.InviteLinkInfo

/**
 * For an admin, the invite links this device made for the room that still work, newest first, each with the day it
 * stops working and Revoke. A revoked link leaves the list, and opening it afterwards says it no longer works.
 */
@Composable
fun InviteLinksSection(session: Session, roomId: String) {
    var version by remember { mutableIntStateOf(0) }
    var links by remember { mutableStateOf<List<InviteLinkInfo>?>(null) }
    var revoking by remember { mutableStateOf<InviteLinkInfo?>(null) }
    LaunchedEffect(roomId, version) { links = session.gatherings.inviteLinks(roomId) }
    Column(Modifier.fillMaxWidth().padding(bottom = Spacing.XL).testTag("invite-links")) {
        SectionTitle(stringResource(R.string.info_links))
        val shown = links ?: return@Column
        if (shown.isEmpty()) {
            Text(
                stringResource(R.string.info_links_none),
                Modifier.padding(horizontal = Spacing.L),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        shown.forEach { link -> LinkRow(link, onRevoke = { revoking = link }) }
    }
    revoking?.let { link ->
        RevokeDialog(
            onRevoke = {
                revoking = null
                session.launch {
                    session.gatherings.revokeInvite(roomId, link.inviteId)
                    version++
                }
            },
            onDismiss = { revoking = null },
        )
    }
}

@Composable
private fun LinkRow(link: InviteLinkInfo, onRevoke: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = Spacing.L, end = Spacing.S, top = Spacing.XS, bottom = Spacing.XS),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.S),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                link.link.substringBefore('#'),
                fontFamily = JetBrainsMono,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                stringResource(R.string.info_link_until, inviteDay(link.expiresAt)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(onClick = onRevoke, modifier = Modifier.testTag("revoke-${link.inviteId}")) {
            Text(stringResource(R.string.info_link_revoke), color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun RevokeDialog(onRevoke: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.info_link_revoke_title)) },
        text = { Text(stringResource(R.string.info_link_revoke_body)) },
        confirmButton = {
            TextButton(onClick = onRevoke, modifier = Modifier.testTag("revoke-confirm")) {
                Text(stringResource(R.string.info_link_revoke), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}
