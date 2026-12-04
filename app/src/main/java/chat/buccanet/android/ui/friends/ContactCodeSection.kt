package chat.buccanet.android.ui.friends

import android.content.ClipData
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.unit.dp
import chat.buccanet.android.Session
import chat.buccanet.android.failureText
import chat.buccanet.android.ui.theme.Buccanet
import chat.buccanet.android.ui.theme.SecondaryButton
import chat.buccanet.android.ui.theme.SectionTitle
import chat.buccanet.android.ui.theme.commandLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The contact link and its QR code, once the core made the link; or why it could not. */
private sealed interface CodeState {
    data object Loading : CodeState
    class Ready(val link: String, val matrix: QrMatrix) : CodeState
    class Failed(val reason: String) : CodeState
}

/**
 * My code: this person's contact link as a QR code drawn on the phone. The link carries the
 * person's card in its fragment, which never reaches the relay.
 */
@Composable
fun ContactCodeSection(session: Session) {
    val code by produceState<CodeState>(CodeState.Loading) {
        value = runCatching { session.people.contactLink() }.fold(
            onSuccess = { link -> CodeState.Ready(link, withContext(Dispatchers.Default) { qrMatrix(link) }) },
            onFailure = { CodeState.Failed(failureText(it)) },
        )
    }
    SectionTitle("My code")
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CodeTile(code)
        Note(
            "A friend scans this code with Scan a code in their app. " +
                "This code and your contact link are the most private way to add you, " +
                "since the relay doesn't see what they carry.",
        )
        (code as? CodeState.Ready)?.let { CopyLink(session, it.link) }
    }
}

/** The square that holds the code: a spinner while the link is made, the failure, or the code. */
@Composable
private fun CodeTile(code: CodeState) {
    val shape = if (Buccanet.terminal) MaterialTheme.shapes.small else RoundedCornerShape(16.dp)
    val frame = if (Buccanet.terminal) Modifier.border(1.dp, MaterialTheme.colorScheme.primary, shape) else Modifier
    Box(
        Modifier.widthIn(max = 280.dp).fillMaxWidth().aspectRatio(1f).then(frame).clip(shape).testTag("contact-code"),
        contentAlignment = Alignment.Center,
    ) {
        when (code) {
            CodeState.Loading -> CircularProgressIndicator()
            is CodeState.Failed -> Text(code.reason, Modifier.padding(16.dp), color = MaterialTheme.colorScheme.error)
            is CodeState.Ready -> QrCode(code.matrix, "Your contact code", Modifier.fillMaxWidth().aspectRatio(1f))
        }
    }
}

@Composable
private fun CopyLink(session: Session, link: String) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    SecondaryButton(onClick = {
        scope.launch {
            clipboard.setClipEntry(ClipData.newPlainText("Buccanet contact link", link).toClipEntry())
            session.notify("Contact link copied. Whoever opens it can add you and message you.")
        }
    }, modifier = Modifier.testTag("copy-code-link")) { Text(commandLabel("Copy my link")) }
}
