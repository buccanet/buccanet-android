package chat.buccanet.android.ui.notifications

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.ui.NoticeHost
import chat.buccanet.android.ui.theme.SectionTitle
import chat.buccanet.android.ui.theme.Spacing
import uniffi.buccanet_ffi.NotificationDefaults

/**
 * How Buccanet notifies by default: a level for direct chats, one for groups, and whether reactions notify. A room's
 * own choice in its details goes before these. Android's own block shows first, apart from these settings.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(session: Session, onBack: () -> Unit) {
    var defaults by remember { mutableStateOf<NotificationDefaults?>(null) }
    LaunchedEffect(Unit) { defaults = runCatching { session.push.defaults() }.getOrNull() }
    val change = { next: NotificationDefaults ->
        defaults = next
        session.launch { runCatching { session.push.setDefaults(next) }.onFailure(session::fail) }
        Unit
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.notify_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_back), stringResource(R.string.profile_back))
                    }
                },
            )
        },
        snackbarHost = { NoticeHost(session) },
    ) { padding ->
        Column(
            Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize().verticalScroll(rememberScrollState())
                .padding(bottom = Spacing.XL),
        ) {
            SystemBlockNotice()
            val current = defaults ?: return@Column
            SectionTitle(stringResource(R.string.notify_direct))
            LevelChoices(current.direct, "default-direct") { change(current.copy(direct = it)) }
            SectionTitle(stringResource(R.string.notify_groups))
            LevelChoices(current.groups, "default-groups") { change(current.copy(groups = it)) }
            ReactionsRow(current.reactions) { change(current.copy(reactions = it)) }
            Text(
                stringResource(R.string.notify_rooms_first),
                Modifier.padding(horizontal = Spacing.L, vertical = Spacing.M),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Whether a reaction to one of the person's messages notifies; the whole row toggles. */
@Composable
private fun ReactionsRow(on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = Spacing.L, vertical = Spacing.M).testTag("default-reactions"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.notify_reactions), style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(R.string.notify_reactions_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(on, onCheckedChange = null)
    }
}
