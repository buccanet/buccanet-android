package chat.buccanet.android.ui.rooms

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.ui.NoticeHost
import chat.buccanet.android.ui.RoomRow
import chat.buccanet.android.ui.theme.Spacing

/**
 * The archived rooms, with their rows' swipes and menus to take them out, and the setting that keeps a room archived
 * when a message arrives.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArchivedScreen(session: Session, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val state by session.state.collectAsState()
    val handling = rememberRoomHandling(session)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.archive_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_back), stringResource(R.string.conversation_back))
                    }
                },
            )
        },
        snackbarHost = { NoticeHost(session) },
    ) { padding ->
        val rooms = state.rooms.archive()
        LazyColumn(Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize().testTag("archive")) {
            item(key = "keep") {
                KeepArchived(state.keepArchived) { keep -> session.launch { session.organizer.keepArchived(keep) } }
            }
            items(rooms, key = { it.roomId }) { room -> RoomRow(state, room, onOpen, handling.actions) }
            if (rooms.isEmpty()) {
                item(key = "empty") {
                    Text(
                        stringResource(R.string.archive_empty),
                        Modifier.padding(Spacing.XL),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
    RoomHandlingDialogs(session, state, handling)
}

@Composable
private fun KeepArchived(keep: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(keep, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = Spacing.L, vertical = Spacing.M).testTag("keep-archived"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.M),
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.archive_keep), style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(R.string.archive_keep_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(keep, onCheckedChange = null)
    }
}
