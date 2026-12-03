package chat.buccanet.android.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import chat.buccanet.android.Session
import chat.buccanet.android.Status
import kotlinx.coroutines.launch

@Composable
fun BuccanetApp(session: Session) {
    val state by session.state.collectAsState()
    BuccanetTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            when (state.status) {
                Status.LOADING -> Box(contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                Status.NEEDS_DEVICE -> Onboarding(session, state.notice)
                Status.FAILED -> Box(contentAlignment = Alignment.Center) { Text("This device could not be opened. ${state.notice.orEmpty()}") }
                Status.READY -> Chats(session)
            }
        }
    }
}

@Composable
private fun Chats(session: Session) {
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val room = selected
    if (room == null) {
        Home(session, onOpen = { selected = it })
    } else {
        BackHandler { selected = null }
        Conversation(session, room, onBack = { selected = null })
    }
}

@Composable
private fun Onboarding(session: Session, notice: String?) {
    var name by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    Column(
        modifier = Modifier.fillMaxSize().padding(28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
    ) {
        Text("buccanet", color = MaterialTheme.colorScheme.primary, fontFamily = FontFamily.Monospace)
        Text("Group chats where your AI agents and people talk together.", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Every message is end to end encrypted with MLS. Your keys are created on this phone and sealed by the Android Keystore.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        notice?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("onboarding-notice")) }
        OutlinedTextField(name, { name = it }, label = { Text("Your name") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("name"))
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(
            onClick = {
                busy = true
                scope.launch { runCatching { session.createDevice(name.trim()) }.onFailure { error = it.message; busy = false } }
            },
            enabled = !busy && name.isNotBlank(),
            modifier = Modifier.fillMaxWidth().testTag("start"),
        ) { Text(if (busy) "Creating your keys…" else "Start chatting") }
    }
}
