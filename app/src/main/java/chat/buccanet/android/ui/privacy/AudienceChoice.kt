package chat.buccanet.android.ui.privacy

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import chat.buccanet.android.R
import chat.buccanet.android.ui.theme.Spacing
import uniffi.buccanet_ffi.Audience

/** Who a shared thing reaches, each audience with the line that says what it does. */
class AudienceWords(
    @param:StringRes val title: Int,
    @param:StringRes val everyone: Int,
    @param:StringRes val contacts: Int,
    @param:StringRes val nobody: Int,
    val tag: String,
)

/** The person's presence: who sees when they are online. */
val PresenceWords = AudienceWords(
    R.string.privacy_presence,
    R.string.privacy_presence_everyone,
    R.string.privacy_presence_contacts,
    R.string.privacy_presence_nobody,
    "privacy-presence",
)

/** The person's profile photo: who receives it. */
val PhotoWords = AudienceWords(
    R.string.privacy_photo,
    R.string.privacy_photo_everyone,
    R.string.privacy_photo_contacts,
    R.string.privacy_photo_nobody,
    "privacy-photo",
)

/** A radio list of Everyone, My contacts and Nobody, each with a line under it that says what it does. */
@Composable
fun AudienceChoice(words: AudienceWords, chosen: Audience, onChoose: (Audience) -> Unit) {
    Column(Modifier.fillMaxWidth().selectableGroup().testTag(words.tag)) {
        Text(
            stringResource(words.title),
            Modifier.padding(horizontal = Spacing.L, vertical = Spacing.S),
            style = MaterialTheme.typography.bodyLarge,
        )
        val options = listOf(
            AudienceOption(Audience.EVERYONE, R.string.privacy_audience_everyone, words.everyone),
            AudienceOption(Audience.CONTACTS, R.string.privacy_audience_contacts, words.contacts),
            AudienceOption(Audience.NOBODY, R.string.privacy_audience_nobody, words.nobody),
        )
        options.forEach { option ->
            AudienceRow(option, option.audience == chosen, "${words.tag}-${option.audience.name.lowercase()}") {
                onChoose(option.audience)
            }
        }
    }
}

/** One audience, its name, and the line that says what choosing it does. */
private class AudienceOption(val audience: Audience, @param:StringRes val label: Int, @param:StringRes val line: Int)

@Composable
private fun AudienceRow(option: AudienceOption, selected: Boolean, tag: String, onPick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton, onClick = onPick)
            .padding(horizontal = Spacing.L, vertical = Spacing.XS).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected, onClick = null)
        Column(Modifier.padding(start = Spacing.M)) {
            Text(stringResource(option.label), style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(option.line),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
