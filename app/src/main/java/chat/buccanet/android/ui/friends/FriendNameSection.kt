package chat.buccanet.android.ui.friends

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.res.stringResource
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.failureText
import chat.buccanet.android.ui.theme.JetBrainsMono
import chat.buccanet.android.ui.theme.SecondaryButton
import chat.buccanet.android.ui.theme.SectionTitle
import chat.buccanet.android.ui.theme.Spacing
import chat.buccanet.android.ui.theme.commandLabel
import chat.buccanet.android.ui.theme.presetCase
import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import uniffi.buccanet_ffi.Handle

/** This person's friend name while it lives: made on demand and counted down to its expiry. */
@Stable
class FriendName(private val session: Session, private val scope: CoroutineScope) {
    var handle by mutableStateOf<Handle?>(null)
        private set
    var busy by mutableStateOf(false)
        private set

    /** The string resource id of why the last request for a name failed, or null. */
    var error by mutableStateOf<Int?>(null)
        private set

    fun create() {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            runCatching { session.people.createHandle() }
                .onSuccess { handle = it }
                .onFailure { error = failureText(it) }
            busy = false
        }
    }
}

@Composable
fun rememberFriendName(session: Session): FriendName {
    val scope = rememberCoroutineScope()
    return remember { FriendName(session, scope) }
}

/** Share my name: a one time name such as @funnyMonkey, its countdown, and Copy and Share. */
@Composable
fun FriendNameSection(name: FriendName) {
    SectionTitle(stringResource(R.string.friends_name_title))
    Column(
        Modifier.fillMaxWidth().padding(horizontal = Spacing.L),
        verticalArrangement = Arrangement.spacedBy(Spacing.M),
    ) {
        val handle = name.handle
        if (handle == null) {
            Note(stringResource(R.string.friends_name_intro))
            SecondaryButton(
                onClick = name::create,
                busy = name.busy,
                modifier = Modifier.testTag("create-friend-name"),
            ) { Text(commandLabel(stringResource(R.string.friends_name_share))) }
        } else {
            LiveName(handle, name)
        }
        name.error?.let { ErrorLine(it) }
    }
}

/** The name in large type with its countdown, or the word that it expired and New name. */
@Composable
private fun LiveName(handle: Handle, name: FriendName) {
    val left = rememberTimeLeft(handle.expiresAt)
    val colors = MaterialTheme.colorScheme
    Text(
        handle.name,
        Modifier.testTag("friend-name"),
        fontFamily = JetBrainsMono,
        style = MaterialTheme.typography.headlineMedium,
        color = if (left == null) colors.onSurfaceVariant else colors.primary,
    )
    if (left == null) {
        Note(stringResource(R.string.friends_name_expired))
        SecondaryButton(onClick = name::create, busy = name.busy, modifier = Modifier.testTag("new-friend-name")) {
            Text(commandLabel(stringResource(R.string.friends_name_new)))
        }
        return
    }
    Text(
        presetCase(stringResource(R.string.friends_name_expires_in, left)),
        Modifier.testTag("friend-name-countdown"),
        style = MaterialTheme.typography.titleSmall,
    )
    Note(stringResource(R.string.friends_name_once))
    NameActions(handle.name)
}

@Composable
private fun NameActions(name: String) {
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.S)) {
        SecondaryButton(onClick = {
            scope.launch { clipboard.setClipEntry(ClipData.newPlainText("Buccanet friend name", name).toClipEntry()) }
        }, modifier = Modifier.testTag("copy-friend-name")) { Text(commandLabel(stringResource(R.string.common_copy))) }
        SecondaryButton(onClick = { shareName(context, name) }, modifier = Modifier.testTag("share-friend-name")) {
            Text(commandLabel(stringResource(R.string.common_share)))
        }
    }
}

/** Opens the share sheet with a line that tells the friend what to do with the name. */
private fun shareName(context: Context, name: String) {
    val send = Intent(Intent.ACTION_SEND)
        .setType("text/plain")
        .putExtra(Intent.EXTRA_TEXT, context.getString(R.string.friends_name_share_text, name))
    context.startActivity(Intent.createChooser(send, context.getString(R.string.friends_name_share_title)))
}

/** The time a name has left, ticking each second until it expires. */
@Composable
private fun rememberTimeLeft(expiresAt: String): String? {
    val expiry = remember(expiresAt) { expiryOf(expiresAt) }
    val left by produceState(timeLeft(expiry, Instant.now()), expiry) {
        while (value != null) {
            delay(1_000)
            value = timeLeft(expiry, Instant.now())
        }
    }
    return left
}

/** A muted line that explains the control beside it. */
@Composable
internal fun Note(text: String, modifier: Modifier = Modifier) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Text(text, modifier, style = MaterialTheme.typography.bodyMedium, color = muted)
}

/** Why the last action failed, next to its control, from the resource id of its sentence. */
@Composable
internal fun ErrorLine(@StringRes message: Int) {
    Text(stringResource(message), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
}
