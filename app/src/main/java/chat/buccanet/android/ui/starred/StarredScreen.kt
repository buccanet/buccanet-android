package chat.buccanet.android.ui.starred

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.ui.NoticeHost
import chat.buccanet.android.ui.displayName
import chat.buccanet.android.ui.listTime
import chat.buccanet.android.ui.localTime
import chat.buccanet.android.ui.rememberDateWords
import chat.buccanet.android.ui.rememberToday
import chat.buccanet.android.ui.theme.Spacing
import kotlinx.coroutines.launch
import uniffi.buccanet_ffi.ChatMessage
import java.time.ZoneId

/**
 * The messages the person starred in every room, newest first, each with its room, author and day. A tap opens the
 * room at the message; a message whose room this device left says so and stays listed until its star is taken back.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StarredScreen(session: Session, onBack: () -> Unit, onOpen: (String, String) -> Unit) {
    val state by session.state.collectAsState()
    var starred by remember { mutableStateOf<List<ChatMessage>?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { starred = session.changes.starred() }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.starred_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_back), stringResource(R.string.conversation_back))
                    }
                },
            )
        },
        snackbarHost = { NoticeHost(session) },
    ) { padding ->
        val shown = starred ?: return@Scaffold
        if (shown.isEmpty()) {
            Empty(Modifier.padding(padding))
            return@Scaffold
        }
        LazyColumn(
            Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize(),
            contentPadding = PaddingValues(bottom = Spacing.XL),
        ) {
            items(shown, key = { "${it.roomId}/${it.id}" }) { message ->
                val room = state.rooms.firstOrNull { it.roomId == message.roomId }
                val roomName = room?.displayName(state.contacts) ?: stringResource(R.string.starred_room_gone)
                val open = { onOpen(message.roomId, message.id) }
                StarredRow(message, roomName, available = room != null, onOpen = open) {
                    scope.launch {
                        session.changes.star(message, false)
                        starred = session.changes.starred()
                    }
                }
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun StarredRow(
    message: ChatMessage,
    roomName: String,
    available: Boolean,
    onOpen: () -> Unit,
    onUnstar: () -> Unit,
) {
    val zone = remember { ZoneId.systemDefault() }
    val day = listTime(localTime(message.at, zone), rememberToday(zone), rememberDateWords(forceTwentyFour = false))
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clickable(enabled = available, onClick = onOpen)
            .padding(start = Spacing.L, top = Spacing.M, bottom = Spacing.M).testTag("starred"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.XXS)) {
            Text(
                stringResource(R.string.starred_where, message.authorName, roomName),
                style = MaterialTheme.typography.labelLarge,
                color = colors.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val gone = message.deleted
            Text(
                if (gone) stringResource(R.string.message_deleted) else message.text,
                style = MaterialTheme.typography.bodyLarge,
                fontStyle = if (gone) FontStyle.Italic else FontStyle.Normal,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Text(day, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        }
        IconButton(onClick = onUnstar, modifier = Modifier.testTag("starred-remove")) {
            Icon(painterResource(R.drawable.ic_star), stringResource(R.string.message_unstar), tint = colors.primary)
        }
    }
}

@Composable
private fun Empty(modifier: Modifier) {
    Column(
        modifier.fillMaxSize().padding(Spacing.XXL),
        verticalArrangement = Arrangement.spacedBy(Spacing.M, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(R.string.starred_empty_title),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.starred_empty_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
