package chat.buccanet.android.ui.privacy

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.ui.theme.SectionTitle
import chat.buccanet.android.ui.theme.Spacing
import uniffi.buccanet_ffi.Privacy

/** The device setting that lets the app read a web page to show its preview before sending a link. */
object LinkPreviews {
    private const val FILE = "privacy"
    private const val KEY = "link_previews"

    fun allowed(context: Context): Boolean =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(KEY, false)

    fun allow(context: Context, allowed: Boolean) =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(KEY, allowed).apply()
}

/**
 * What this person shares: typing and read positions, each reciprocal, then who sees when they are online and who
 * receives their photo, everyone, contacts or nobody, all applied to what the device sends, then link previews, which read the page of a link from this phone before it is sent and are off until turned on.
 */
@Composable
fun PrivacySection(session: Session) {
    val loaded by produceState<Privacy?>(null) { value = session.client?.let { session.core { it.privacy() } } }
    var privacy by remember(loaded) { mutableStateOf(loaded) }
    val context = LocalContext.current
    var previews by remember { mutableStateOf(LinkPreviews.allowed(context)) }
    val current = privacy ?: return
    val change = { next: Privacy ->
        privacy = next
        session.launch {
            runCatching { session.client?.let { session.core { it.setPrivacy(next) } } }.onFailure(session::fail)
        }
        Unit
    }
    Column(Modifier.fillMaxWidth().testTag("privacy")) {
        SectionTitle(stringResource(R.string.privacy_shared_title))
        Toggle(R.string.privacy_typing, R.string.privacy_typing_body, current.shareTyping, "privacy-typing") {
            change(current.copy(shareTyping = it))
        }
        Toggle(R.string.privacy_read, R.string.privacy_read_body, current.shareRead, "privacy-read") {
            change(current.copy(shareRead = it))
        }
        AudienceChoice(PresenceWords, current.presence) { change(current.copy(presence = it)) }
        AudienceChoice(PhotoWords, current.photo) { change(current.copy(photo = it)) }
        Toggle(R.string.privacy_previews, R.string.privacy_previews_body, previews, "privacy-previews") {
            previews = it
            LinkPreviews.allow(context, it)
        }
    }
}

@Composable
private fun Toggle(@StringRes title: Int, @StringRes body: Int, on: Boolean, tag: String, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = Spacing.L, vertical = Spacing.S).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = Spacing.M)) {
            Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(on, onCheckedChange = null)
    }
}
