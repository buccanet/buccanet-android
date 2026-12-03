package chat.buccanet.android.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import chat.buccanet.android.Session
import chat.buccanet.android.Status
import kotlinx.coroutines.launch

@Composable
fun BuccanetApp(session: Session) {
    val state by session.state.collectAsState()
    BuccanetTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            when (state.status) {
                Status.LOADING -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                Status.NEEDS_DEVICE -> Onboarding(session, state.notice)
                Status.FAILED -> Failed(state.notice, onRetry = { session.boot() })
                Status.READY -> {
                    AskForNotifications()
                    Chats(session)
                }
            }
        }
    }
}

/** The device could not start, often because the relay was out of reach; Try again starts it once more. */
@Composable
private fun Failed(reason: String?, onRetry: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("This device could not be opened", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        reason?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center) }
        Button(onClick = onRetry, modifier = Modifier.testTag("retry")) { Text("Try again") }
    }
}

/** Android 13 and later ask once, after the device is ready, before the app may notify. */
@Composable
private fun AskForNotifications() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    var asked by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { asked = true }
    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (!granted && !asked) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}

@Composable
private fun Chats(session: Session) {
    val state by session.state.collectAsState()
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(state.requestedRoom, state.rooms) {
        val wanted = state.requestedRoom ?: return@LaunchedEffect
        if (state.rooms.any { it.roomId == wanted }) {
            selected = wanted
            session.requestTaken()
        }
    }
    val room = selected
    DisposableEffect(room) {
        session.onScreen = room
        onDispose { session.onScreen = null }
    }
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
