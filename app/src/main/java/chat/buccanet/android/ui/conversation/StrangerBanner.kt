package chat.buccanet.android.ui.conversation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.ui.contacts.BlockDialog
import chat.buccanet.android.ui.contacts.blockPerson
import chat.buccanet.android.ui.report.ReportSheet
import chat.buccanet.android.ui.report.reportTarget
import chat.buccanet.android.ui.theme.Spacing
import uniffi.buccanet_ffi.RoomInfo

/**
 * A calm note at the top of a direct chat with someone not in the person's contacts: who they are not, then Add and
 * Block, with Report offered from Block. It signals a risk to weigh and claims nothing about the person; it goes once
 * they are added.
 */
@Composable
fun StrangerBanner(session: Session, room: RoomInfo) {
    if (!room.stranger) return
    val other = room.members.firstOrNull { !it.own } ?: return
    val personId = other.personId ?: return
    var blocking by remember { mutableStateOf(false) }
    var reporting by remember { mutableStateOf(false) }
    val resources = LocalResources.current
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth().testTag("stranger"),
    ) {
        Column(Modifier.padding(horizontal = Spacing.L, vertical = Spacing.S)) {
            Text(stringResource(R.string.stranger_title), style = MaterialTheme.typography.titleSmall)
            Text(
                stringResource(R.string.stranger_body, other.name),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.S)) {
                TextButton(
                    onClick = {
                        session.launch { runCatching { session.people.addContact(personId) }.onFailure(session::fail) }
                    },
                    modifier = Modifier.testTag("stranger-add"),
                ) { Text(stringResource(R.string.stranger_add)) }
                TextButton(onClick = { blocking = true }, modifier = Modifier.testTag("stranger-block")) {
                    Text(stringResource(R.string.common_block), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
    if (blocking) {
        BlockDialog(
            other.name,
            onBlock = {
                blocking = false
                session.launch { session.blockPerson(personId, other.name, resources) }
            },
            onDismiss = { blocking = false },
            onReport = {
                blocking = false
                reporting = true
            },
        )
    }
    if (reporting) ReportSheet(session, other.reportTarget(room.roomId), onDismiss = { reporting = false })
}
