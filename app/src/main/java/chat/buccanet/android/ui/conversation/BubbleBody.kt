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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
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
    LongText(message, ink, foot)
    if (message.unsupported) UnsupportedNote(ink.meta)
}

/** Lines a long text shows before Read more. */
private const val FOLDED_LINES = 30

/**
 * The characters a folded text lays out: more than [FOLDED_LINES] lines take on a phone, and far fewer than the
 * 16,000 a message may carry, whose whole layout is what a fold saves.
 */
private const val FOLDED_CHARS = 6_000

/** The text of a message: past [FOLDED_LINES] lines it folds, and Read more opens it in place. */
@Composable
private fun LongText(message: ChatMessage, ink: BubbleInk, foot: @Composable () -> Unit) {
    val text = rememberMessageText(message.text, message.unreadable, ink.look, message.mentionsAll)
    var open by rememberSaveable(message.id) { mutableStateOf(false) }
    var cut by remember(message.id) { mutableStateOf(false) }
    val long = text.length > FOLDED_CHARS
    val shown = if (open || !long) text else remember(text) { text.foldedStart() }
    val fold = if (open) Fold.Open else remember(message.id) { Fold(FOLDED_LINES) { cut = it } }
    val style = emojiStyle(message.largeEmoji.toInt())
    TextWithMeta(shown, ink.text, message.unreadable, style = style, fold = fold, meta = foot)
    if (!open && (cut || long)) ReadMore(ink.look.linkColor) { open = true }
}

/** The first [FOLDED_CHARS] of a text, without splitting a character made of two UTF-16 units. */
private fun AnnotatedString.foldedStart(): AnnotatedString {
    val end = if (Character.isHighSurrogate(this[FOLDED_CHARS - 1])) FOLDED_CHARS - 1 else FOLDED_CHARS
    return subSequence(0, end)
}

/** Opens a folded text where it stands. */
@Composable
private fun ReadMore(color: Color, onOpen: () -> Unit) {
    Text(
        stringResource(R.string.message_read_more),
        Modifier.heightIn(min = Spacing.TouchTarget).clickable(role = Role.Button, onClick = onOpen)
            .wrapContentHeight().testTag("read-more"),
        style = MaterialTheme.typography.labelLarge,
        color = color,
    )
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
