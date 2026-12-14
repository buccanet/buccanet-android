package chat.buccanet.android.ui.conversation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import chat.buccanet.android.R
import chat.buccanet.android.ui.theme.Spacing
import chat.buccanet.android.ui.theme.presetCase
import chat.buccanet.android.ui.wallpaper.LocalRoomLook

/** A centred label between two hairlines, read as a heading by TalkBack. */
@Composable
private fun LabelledRule(label: String, ink: Color, rule: Color, modifier: Modifier) {
    // Over a wallpaper the label sits on an opaque chip, so it reads on a light, dark or busy picture alike.
    val look = LocalRoomLook.current?.takeIf { it.onWallpaper }
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        HorizontalDivider(Modifier.weight(1f), color = if (look != null) Color.Transparent else rule)
        Text(
            presetCase(label),
            Modifier.padding(horizontal = Spacing.M).then(
                if (look !=
                    null
                ) {
                    Modifier.background(look.chip, MaterialTheme.shapes.small).padding(
                        horizontal = Spacing.M,
                        vertical = Spacing.XXS,
                    )
                } else {
                    Modifier
                },
            ).semantics { heading() },
            style = MaterialTheme.typography.labelLarge,
            color = look?.onChip ?: ink,
        )
        HorizontalDivider(Modifier.weight(1f), color = if (look != null) Color.Transparent else rule)
    }
}

/** The day the messages under it were written. */
@Composable
fun DaySeparator(label: String) {
    val colors = MaterialTheme.colorScheme
    val space = Modifier.padding(top = Spacing.L, bottom = Spacing.XXS)
    LabelledRule(label, colors.onSurfaceVariant, colors.outlineVariant, space)
}

/** Where the messages the person had not read start when the room opened. It stays until the room closes. */
@Composable
fun UnreadSeparator() {
    val colors = MaterialTheme.colorScheme
    LabelledRule(
        stringResource(R.string.conversation_unread),
        colors.primary,
        colors.primary,
        Modifier.padding(top = Spacing.L, bottom = Spacing.XXS).testTag("unread-separator"),
    )
}

@Composable
fun EmptyConversation(direct: Boolean, modifier: Modifier) {
    Column(
        modifier.fillMaxWidth().padding(Spacing.XXL),
        verticalArrangement = Arrangement.spacedBy(Spacing.S, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(R.string.conversation_empty_title),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(if (direct) R.string.chat_empty_body else R.string.conversation_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
