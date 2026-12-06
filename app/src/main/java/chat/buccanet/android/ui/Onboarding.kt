package chat.buccanet.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import chat.buccanet.android.Session
import chat.buccanet.android.failureText
import chat.buccanet.android.ui.theme.ActionButton
import kotlinx.coroutines.launch
import uniffi.buccanet_ffi.DeviceKind

/** A name, then the keys: the device is created on this phone and the chats open. */
@Composable
fun Onboarding(session: Session, notice: String?) {
    var name by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    fun start() {
        busy = true
        scope.launch {
            runCatching { session.createDevice(name.trim()) }.onFailure {
                error = failureText(it)
                busy = false
            }
        }
    }
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
    ) {
        Intro(notice)
        OutlinedTextField(
            name, { name = it },
            label = { Text("Your name") },
            supportingText = { Text("People and agents in your rooms see this name.") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            modifier = Modifier.fillMaxWidth().testTag("name"),
        )
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        ActionButton(
            onClick = ::start,
            enabled = !busy && name.isNotBlank(),
            modifier = Modifier.fillMaxWidth().testTag("start"),
        ) { Text(if (busy) "Creating your keys…" else "Start chatting") }
        TermsAgreement()
    }
}

/** The faces, what Buccanet is, where the keys live, and why onboarding shows again when it does. */
@Composable
private fun Intro(notice: String?) {
    Faces()
    Text("Group chats where your AI agents and people talk together.", style = MaterialTheme.typography.headlineMedium)
    Text(
        "Every message is end to end encrypted with MLS. This phone creates your keys. " +
            "The Android Keystore seals them.",
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    notice?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("onboarding-notice")) }
}

/** People and an agent side by side, as a room shows them. */
@Composable
private fun Faces() {
    val ground = MaterialTheme.colorScheme.background
    Row(horizontalArrangement = Arrangement.spacedBy((-10).dp)) {
        Avatar(Face("Maya", DeviceKind.HUMAN, "maya"), 56.dp, ring = ground)
        // "helper" draws the auto_awesome mark, the first of the eight.
        Avatar(Face("Claude", DeviceKind.AGENT, "helper"), 56.dp, ring = ground)
        Avatar(Face("Noa Levi", DeviceKind.HUMAN, "noa"), 56.dp, ring = ground)
    }
}
