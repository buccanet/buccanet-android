package chat.buccanet.android.ui.conversation

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Constraints
import chat.buccanet.android.ui.theme.Spacing

/**
 * A message's text with its web addresses, email addresses and phone numbers as links in [linkColor]. A tap on a link
 * opens it; a phone with no app for it leaves the text as it is.
 */
fun linkified(text: String, linkColor: Color, opener: UriHandler): AnnotatedString = buildAnnotatedString {
    append(text)
    val styles = TextLinkStyles(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline))
    findLinks(text).forEach { link ->
        val annotation = LinkAnnotation.Url(link.target, styles) { runCatching { opener.openUri(link.target) } }
        addLink(annotation, link.start, link.end)
    }
}

/** The text of a bubble. A message this phone could not decrypt reads as a dimmed notice without links. */
@Composable
fun rememberMessageText(text: String, unreadable: Boolean, linkColor: Color): AnnotatedString {
    val opener = LocalUriHandler.current
    return remember(text, unreadable, linkColor, opener) {
        if (unreadable) AnnotatedString(text) else linkified(text, linkColor, opener)
    }
}

/**
 * A bubble's text with its time and ticks. The foot shares the last line when the text leaves room for it, as for
 * "OK", and takes a line of its own under longer text. The decision rests on the width of the last line as laid
 * out, emoji included.
 */
@Composable
fun TextWithMeta(text: AnnotatedString, color: Color, unreadable: Boolean, meta: @Composable () -> Unit) {
    val lastLayout = remember { arrayOfNulls<TextLayoutResult>(1) }
    val content = @Composable {
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = if (unreadable) MaterialTheme.colorScheme.onSurfaceVariant else color,
            fontStyle = if (unreadable) FontStyle.Italic else FontStyle.Normal,
            onTextLayout = { lastLayout[0] = it },
        )
        meta()
    }
    Layout(content) { (textPart, metaPart), constraints ->
        val shown = textPart.measure(constraints.copy(minWidth = 0))
        val foot = metaPart.measure(Constraints())
        val gap = Spacing.S.roundToPx()
        val lastLine = lastLayout[0]?.let { it.getLineRight(it.lineCount - 1) - it.getLineLeft(it.lineCount - 1) }
        val lastWidth = lastLine?.toInt() ?: shown.width
        val inline = lastWidth + gap + foot.width <= constraints.maxWidth
        val width = if (inline) maxOf(shown.width, lastWidth + gap + foot.width) else maxOf(shown.width, foot.width)
        val height = if (inline) maxOf(shown.height, foot.height) else shown.height + foot.height
        layout(width.coerceAtMost(constraints.maxWidth), height) {
            shown.placeRelative(0, 0)
            foot.placeRelative(width - foot.width, height - foot.height)
        }
    }
}
