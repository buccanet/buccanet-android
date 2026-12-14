package chat.buccanet.android.ui.conversation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.ui.theme.Spacing
import uniffi.buccanet_ffi.ChatMessage
import uniffi.buccanet_ffi.Quote

/** The bar at the start of a quote that ties it to the message it shows. */
private val QuoteBar = 3.dp

/** What a quote shows of a message: its author and a line of its text, or what stands in for it. */
class QuoteLook(val author: String, val excerpt: String, val gone: Boolean)

@Composable
fun Quote.look(): QuoteLook = when {
    deleted -> QuoteLook(authorAndRoom(), stringResource(R.string.message_deleted), gone = true)

    else -> {
        val words = plain(excerpt).ifBlank { stringResource(R.string.message_attachment) }
        QuoteLook(authorAndRoom(), words, gone = false)
    }
}

/** A quote's words without the markers of bold, italic, strike and code. */
private fun plain(text: String) = parseMarkup(text).visible

/** A reply the room kept with its draft can still be answered: the message is on this phone and not deleted. */
val Quote.reachable: Boolean get() = available && !deleted

/** The reply bar over the composer: the message's first line, or why it can no longer be answered. */
@Composable
fun Quote.barLook(): QuoteLook = when {
    reachable -> QuoteLook(
        barAuthor(),
        plain(excerpt).ifBlank { stringResource(R.string.message_attachment) }.lines().first(),
        gone = false,
    )

    else -> QuoteLook(barAuthor(), stringResource(R.string.message_reply_unavailable), gone = true)
}

/** The quote's author, and for a private reply the room its message came from. */
@Composable
private fun Quote.authorAndRoom(): String {
    val origin = origin ?: return author()
    val room = origin.roomTitle ?: stringResource(R.string.rooms_untitled)
    return stringResource(R.string.quote_from_room, author(), room)
}

/** The reply bar's first line: the author, or "Replying to" the author and the room for a private reply. */
@Composable
private fun Quote.barAuthor(): String {
    val origin = origin ?: return author()
    val room = origin.roomTitle ?: stringResource(R.string.rooms_untitled)
    return stringResource(R.string.quote_replying_privately, author(), room)
}

/** Who wrote the quoted message: "You" for the person's own, else the author's name. */
@Composable
private fun Quote.author(): String = if (own) stringResource(R.string.quote_you) else authorName

/**
 * A compact quote: a coloured bar, the author, and one or two lines of the text, cut short. [onClick] jumps to the
 * message; [onClose] takes the quote off the composer.
 */
@Composable
fun QuoteCard(
    look: QuoteLook,
    accent: Color,
    modifier: Modifier = Modifier,
    ink: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    onClick: (() -> Unit)? = null,
    onClose: (() -> Unit)? = null,
) {
    val shape = MaterialTheme.shapes.small
    val tap = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    Row(
        modifier.clip(shape).background(accent.copy(alpha = 0.10f)).then(tap).height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(QuoteBar).fillMaxHeight().background(accent))
        Column(Modifier.weight(1f, fill = onClose != null).padding(horizontal = Spacing.S, vertical = Spacing.XS)) {
            Text(look.author, style = MaterialTheme.typography.labelLarge, color = accent, maxLines = 1)
            Text(
                look.excerpt,
                style = MaterialTheme.typography.bodyMedium,
                color = ink,
                fontStyle = if (look.gone) FontStyle.Italic else FontStyle.Normal,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (onClose != null) {
            IconButton(onClick = onClose, modifier = Modifier.testTag("quote-close")) {
                Icon(painterResource(R.drawable.ic_close), stringResource(R.string.message_reply_cancel))
            }
        }
    }
}

/** Over the composer: the message the next text answers or the banner of an edit, then the preview of its link. */
@Composable
fun ComposerContext(composition: Composition) {
    val accent = MaterialTheme.colorScheme.primary
    val editing = composition.editing
    val reply = composition.replyTo
    val space = Modifier.fillMaxWidth().padding(start = Spacing.S, end = Spacing.S, top = Spacing.S)
    when {
        editing != null -> EditBanner(editing, composition::cancelEdit, space.testTag("edit-banner"))

        reply != null -> QuoteCard(
            reply.barLook(),
            accent,
            space.testTag(if (reply.reachable) "reply-card" else "reply-card-unavailable"),
            onClose = composition::dropReply,
        )
    }
    composition.preview?.let {
        LinkCard(it, MaterialTheme.colorScheme.onSurface, space, onRemove = composition::dismissPreview)
    }
}

@Composable
private fun EditBanner(message: ChatMessage, onCancel: () -> Unit, modifier: Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.S),
    ) {
        Icon(painterResource(R.drawable.ic_edit), null, tint = accent)
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.message_editing), style = MaterialTheme.typography.labelLarge, color = accent)
            Text(
                message.text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onCancel, modifier = Modifier.testTag("edit-cancel")) {
            Icon(painterResource(R.drawable.ic_close), stringResource(R.string.message_edit_cancel))
        }
    }
}
