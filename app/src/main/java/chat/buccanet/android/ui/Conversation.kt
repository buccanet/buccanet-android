package chat.buccanet.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableStateListOf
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
import java.util.UUID
import kotlinx.coroutines.launch
import uniffi.buccanet_ffi.ChatMessage
import uniffi.buccanet_ffi.DeviceKind

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Conversation(session: Session, roomId: String, onBack: () -> Unit) {
    val state by session.state.collectAsState()
    val room = state.rooms.firstOrNull { it.roomId == roomId } ?: return
    val messages = state.messages[roomId].orEmpty()
    val waiting = state.pending.filter { it.roomId == roomId }
    var people by remember { mutableStateOf(false) }
    var invite by remember { mutableStateOf<String?>(null) }
    // Texts on their way to the relay, shown at the end of the conversation until it accepts them.
    val outgoing = remember { mutableStateListOf<Outgoing>() }
    val list = rememberLazyListState()
    LaunchedEffect(roomId) { session.refreshMessages(roomId) }
    // The list is laid out from the bottom, so its first item is the newest.
    LaunchedEffect(messages.size, outgoing.size) { list.animateScrollToItem(0) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(room.displayName(state.contacts) ?: "Untitled room", maxLines = 1) },
                navigationIcon = { TextButton(onClick = onBack) { Text("‹") } },
                actions = {
                    TextButton(onClick = { people = true }) { Text("People") }
                    InviteAction(session, roomId, onLink = { invite = it })
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().imePadding()) {
            WaitingBanner(waiting.map { it.name }, onReview = { people = true })
            Messages(messages, outgoing, list, Modifier.weight(1f))
            Composer(session, roomId, outgoing)
        }
    }
    if (people) MembersSheet(session, room, onDismiss = { people = false })
    invite?.let { link -> InviteDialog(link, onDismiss = { invite = null }) }
}

/** Creates an invite link; the relay takes a moment, so the button turns into a spinner meanwhile. */
@Composable
private fun InviteAction(session: Session, roomId: String, onLink: (String) -> Unit) {
    var inviting by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    if (inviting) {
        CircularProgressIndicator(Modifier.padding(horizontal = 12.dp).size(20.dp), strokeWidth = 2.dp)
        return
    }
    TextButton(onClick = {
        inviting = true
        scope.launch {
            runCatching { session.invite(roomId) }.onSuccess(onLink).onFailure { session.notify(it.message.orEmpty()) }
            inviting = false
        }
    }) { Text("Invite") }
}

private class Outgoing(val text: String) {
    val id = UUID.randomUUID().toString()
}

/** Someone asks to join this room; Review opens the people sheet where the admin answers. */
@Composable
private fun WaitingBanner(names: List<String>, onReview: () -> Unit) {
    val first = names.firstOrNull() ?: return
    val label = if (names.size == 1) "$first asks to join. Review" else "${names.size} people ask to join. Review"
    Text(
        label,
        Modifier.fillMaxWidth().background(Signal.copy(alpha = 0.22f)).clickable(onClick = onReview).padding(10.dp).testTag("join-waiting"),
        fontWeight = FontWeight.SemiBold,
        style = MaterialTheme.typography.bodySmall,
    )
}

/** The conversation, newest at the bottom, with the texts still on their way after it. */
@Composable
private fun Messages(messages: List<ChatMessage>, outgoing: List<Outgoing>, list: LazyListState, modifier: Modifier) {
    LazyColumn(
        modifier.fillMaxWidth().padding(horizontal = 12.dp),
        state = list,
        reverseLayout = true,
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.Bottom),
    ) {
        items(outgoing.asReversed(), key = { it.id }) { SendingBubble(it.text) }
        items(messages.size, key = { messages[messages.lastIndex - it].seq.toLong() }) { reversed ->
            val index = messages.lastIndex - reversed
            val message = messages[index]
            val showAuthor = index == 0 || messages[index - 1].senderDeviceId != message.senderDeviceId
            Bubble(message, showAuthor)
        }
    }
}

/** A text the relay has not accepted yet. */
@Composable
private fun SendingBubble(text: String) {
    Row(Modifier.fillMaxWidth()) {
        Spacer(Modifier.weight(1f))
        Column(
            Modifier.widthIn(max = 300.dp)
                .background(Signal.copy(alpha = 0.10f), RoundedCornerShape(16.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Text(text)
            Text("Sending", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Composer(session: Session, roomId: String, outgoing: MutableList<Outgoing>) {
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
                val pending = Outgoing(draft.trim())
                draft = ""
                outgoing.add(pending)
                scope.launch {
                    runCatching { session.send(roomId, pending.text) }.onFailure {
                        draft = pending.text
                        session.notify(it.message.orEmpty())
                    }
                    outgoing.remove(pending)
                }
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
