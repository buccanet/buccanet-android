package chat.buccanet.android.ui.conversation

import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.ui.theme.Spacing
import uniffi.buccanet_ffi.ChatMessage

/** The colours inside one bubble: its text, its time and marks, its links and names, and how its text looks. */
class BubbleInk(val text: Color, val meta: Color, val accent: Color, val look: TextLook)

/** What the foot of a bubble marks besides time and tick: an edit, a star, a pin and a timer. */
data class MetaMarks(
    val edited: Boolean = false,
    val starred: Boolean = false,
    val pinned: Boolean = false,
    val disappearing: Boolean = false,
)

fun ChatMessage.marks() = MetaMarks(
    edited = editedAt != null && !deleted,
    starred = starred,
    pinned = pinned,
    disappearing = expiresAtMs != null,
)

/**
 * The inside of a bubble, top to bottom: Forwarded, the quote of the message it answers, its attachments, its poll or
 * event, then its text with the time and marks at the foot. A message deleted for everyone says so in its place.
 */
@Composable
fun ColumnScope.BubbleBody(message: ChatMessage, time: String, tick: Tick?, ink: BubbleInk, handlers: MessageHandlers) {
    val foot = @Composable { BubbleMeta(time, tick, ink.meta, message.marks()) }
    if (message.deleted) {
        val words = AnnotatedString(stringResource(R.string.message_deleted))
        TextWithMeta(words, ink.meta, unreadable = true, modifier = Modifier.testTag("deleted"), meta = foot)
        return
    }
    if (message.forwarded) ForwardedLabel(ink.meta)
    message.replyTo?.let { quote ->
        val tag = Modifier.testTag("bubble-quote")
        QuoteCard(
            quote.look(),
            ink.accent,
            tag,
            ink = ink.text.copy(alpha = 0.8f),
            onClick = { handlers.onQuote(message) },
        )
    }
    MessageAttachments(message, ink, handlers)
    MessageExtras(message, ink, handlers)
    message.linkPreview?.let { LinkCard(it, ink.text) }
    // The text of a poll, an event or a contact card is the fallback for versions that do not show them.
    if (message.text.isBlank() || message.poll != null || message.event != null || message.contact != null) {
        Row(Modifier.align(Alignment.End)) { foot() }
        return
    }
    val text = rememberMessageText(message.text, message.unreadable, ink.look, message.mentionsAll)
    TextWithMeta(text, ink.text, message.unreadable, style = emojiStyle(message.largeEmoji.toInt()), meta = foot)
    if (message.unsupported) UnsupportedNote(ink.meta)
}

/**
 * The size of a message's text: one to three emoji alone, as the core counts them so every app agrees, show larger
 * the fewer they are; any other text keeps the body size.
 */
@Composable
private fun emojiStyle(largeEmoji: Int): TextStyle {
    val type = MaterialTheme.typography
    return when (largeEmoji) {
        1 -> type.displayMedium
        2 -> type.displaySmall
        3 -> type.headlineLarge
        else -> type.bodyLarge
    }
}

@Composable
private fun ForwardedLabel(color: Color) {
    Row(
        Modifier.testTag("forwarded"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.XS),
    ) {
        Icon(painterResource(R.drawable.ic_forward), null, Modifier.size(14.dp), tint = color)
        Text(
            stringResource(R.string.message_forwarded),
            style = MaterialTheme.typography.labelMedium,
            color = color,
            fontStyle = FontStyle.Italic,
        )
    }
}

/** Under a message of a kind this version does not show: its fallback text, then a word on updating. */
@Composable
private fun UnsupportedNote(color: Color) {
    Text(
        stringResource(R.string.message_unsupported),
        Modifier.testTag("unsupported"),
        style = MaterialTheme.typography.labelMedium,
        color = color,
        fontStyle = FontStyle.Italic,
    )
}
