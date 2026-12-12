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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.failureText
import chat.buccanet.android.ui.theme.ActionButton
import chat.buccanet.android.ui.theme.Spacing
import kotlinx.coroutines.launch
import uniffi.buccanet_ffi.DeviceKind

/** The size of the faces at the top of onboarding. */
private val IntroFaceSize = 56.dp

/** Asks for a name, then creates the device and its keys on this phone, and the chats open. */
@Composable
fun Onboarding(session: Session, notice: String?) {
    var name by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Int?>(null) }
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
        Modifier.fillMaxSize().safeDrawingPadding().imePadding().verticalScroll(rememberScrollState())
            .padding(Spacing.XL),
        verticalArrangement = Arrangement.spacedBy(Spacing.L, Alignment.CenterVertically),
    ) {
        Intro(notice)
        OutlinedTextField(
            name,
            { name = it },
            label = { Text(stringResource(R.string.onboarding_name)) },
            supportingText = { Text(stringResource(R.string.onboarding_name_supporting)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            modifier = Modifier.fillMaxWidth().testTag("name"),
        )
        error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
        ActionButton(
            onClick = ::start,
            enabled = !busy && name.isNotBlank(),
            modifier = Modifier.fillMaxWidth().testTag("start"),
        ) { Text(stringResource(if (busy) R.string.onboarding_creating_keys else R.string.onboarding_start)) }
        TermsAgreement()
    }
}

/** Shows the faces, what Buccanet is, where the keys live, and why onboarding shows again when it does. */
@Composable
private fun Intro(notice: String?) {
    Faces()
    Text(stringResource(R.string.onboarding_title), style = MaterialTheme.typography.headlineMedium)
    Text(
        stringResource(R.string.onboarding_keys),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    notice?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("onboarding-notice")) }
}

/** Draws people and an agent side by side, as a room shows them. */
@Composable
private fun Faces() {
    val ground = MaterialTheme.colorScheme.background
    Row(horizontalArrangement = Arrangement.spacedBy(-Spacing.M)) {
        Avatar(Face("Maya", DeviceKind.HUMAN, "maya"), IntroFaceSize, ring = ground)
        // "helper" draws the auto_awesome mark, the first of the eight.
        Avatar(Face("Claude", DeviceKind.AGENT, "helper"), IntroFaceSize, ring = ground)
        Avatar(Face("Noa Levi", DeviceKind.HUMAN, "noa"), IntroFaceSize, ring = ground)
    }
}
