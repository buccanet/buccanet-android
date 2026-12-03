package chat.buccanet.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import chat.buccanet.android.Session
import kotlinx.coroutines.launch
import uniffi.buccanet_ffi.ChatMessage
import uniffi.buccanet_ffi.DeviceKind

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Conversation(session: Session, roomId: String, onBack: () -> Unit) {
    val state by session.state.collectAsState()
    val room = state.rooms.firstOrNull { it.roomId == roomId } ?: return
    val messages = state.messages[roomId].orEmpty()
    var people by remember { mutableStateOf(false) }
    var invite by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val list = rememberLazyListState()
    LaunchedEffect(roomId) { session.refreshMessages(roomId) }
    LaunchedEffect(messages.size) { if (messages.isNotEmpty()) list.animateScrollToItem(messages.lastIndex) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(room.displayName(state.contacts) ?: "Untitled room", maxLines = 1) },
                navigationIcon = { TextButton(onClick = onBack) { Text("‹") } },
                actions = {
                    TextButton(onClick = { people = true }) { Text("People") }
                    TextButton(onClick = { scope.launch { invite = session.invite(roomId) } }) { Text("Invite") }
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().imePadding()) {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp),
                state = list,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                itemsIndexed(messages, key = { _, message -> message.seq.toLong() }) { index, message ->
                    val showAuthor = index == 0 || messages[index - 1].senderDeviceId != message.senderDeviceId
                    Bubble(message, showAuthor)
                }
            }
            Composer(session, roomId)
        }
    }
    if (people) MembersSheet(session, room, onDismiss = { people = false })
    invite?.let { link -> InviteDialog(link, onDismiss = { invite = null }) }
}

@Composable
private fun Composer(session: Session, roomId: String) {
    var draft by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    Row(
        Modifier.fillMaxWidth().padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        OutlinedTextField(
            draft, { draft = it }, placeholder = { Text("Message the room") },
            modifier = Modifier.weight(1f).testTag("composer"), maxLines = 6,
        )
        Button(
            onClick = {
                val text = draft.trim()
                draft = ""
                scope.launch { runCatching { session.send(roomId, text) }.onFailure { draft = text } }
            },
            enabled = draft.isNotBlank(),
            modifier = Modifier.testTag("send"),
        ) { Text("Send") }
    }
}

@Composable
private fun Bubble(message: ChatMessage, showAuthor: Boolean) {
    val agent = message.authorKind == DeviceKind.AGENT
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (message.own) Spacer(Modifier.weight(1f))
        if (!message.own && showAuthor) Avatar(message.authorName, message.authorKind, 30.dp)
        if (!message.own && !showAuthor) Spacer(Modifier.widthIn(min = 30.dp))
        Column(
            Modifier.widthIn(max = 300.dp)
                .background(
                    if (message.own) Signal.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant,
                    RoundedCornerShape(16.dp),
                )
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            if (showAuthor && !message.own) {
                Text(
                    message.authorName,
                    color = if (agent) AgentBlue else Signal,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = if (agent) FontFamily.Monospace else FontFamily.Default,
                )
            }
            MessageText(message)
            Text(
                if (message.shared) "shared" else message.at.substring(11, 16),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The core words a message this device could not decrypt in its text, which reads as a notice. */
@Composable
private fun MessageText(message: ChatMessage) {
    if (message.unreadable) {
        Text(message.text, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant)
    } else {
        Text(message.text)
    }
}
