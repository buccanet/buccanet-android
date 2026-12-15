package chat.buccanet.android.ui.conversation

import androidx.compose.ui.text.TextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import chat.buccanet.android.ui.theme.Spacing

/** A member a text may name with `@`, and what a tap on the name opens. */
class Mentionable(val name: String, val deviceId: String)

/** What a bubble's text shows besides its words: links, names of members and the colours they take. */
class TextLook(
    val linkColor: Color,
    val members: List<Mentionable> = emptyList(),
    val onMention: (String) -> Unit = {},
)

/** The `@all` and `@everyone` an admin writes, as words of their own. */
private val Everyone = Regex("""(?i)(?<![\w@])@(all|everyone)\b""")

/**
 * A message's text with its markup applied, its web addresses, email addresses and phone numbers as links, and the
 * members it names highlighted. A tap on a link opens it; a tap on a name opens the member.
 */
fun styledText(text: String, look: TextLook, mentionsAll: Boolean, opener: UriHandler): AnnotatedString {
    val literal = findLinks(text).map { it.start until it.end }
    val markup = parseMarkup(text, literal)
    val visible = markup.visible
    return buildAnnotatedString {
        append(visible)
        markup.spans.forEach { addStyle(it.style.spanStyle(), it.start, it.end) }
        val styles = TextLinkStyles(SpanStyle(color = look.linkColor, textDecoration = TextDecoration.Underline))
        findLinks(visible).forEach { link ->
            val annotation = LinkAnnotation.Url(link.target, styles) { runCatching { opener.openUri(link.target) } }
            addLink(annotation, link.start, link.end)
        }
        val nameStyle = SpanStyle(color = look.linkColor, fontWeight = FontWeight.SemiBold)
        val named = TextLinkStyles(nameStyle)
        mentionsIn(visible, look.members).forEach { (range, deviceId) ->
            addLink(LinkAnnotation.Clickable(deviceId, named) { look.onMention(deviceId) }, range.first, range.last + 1)
        }
        if (mentionsAll) {
            Everyone.findAll(visible).forEach { addStyle(nameStyle, it.range.first, it.range.last + 1) }
        }
    }
}

/** Where the text names each member with `@` and the member's full name, longer names first, as the core reads it. */
fun mentionsIn(text: String, members: List<Mentionable>): List<Pair<IntRange, String>> {
    val found = mutableListOf<Pair<IntRange, String>>()
    members.filter { it.name.isNotBlank() }.sortedByDescending { it.name.length }.forEach { member ->
        var from = 0
        while (true) {
            val at = text.indexOf("@${member.name}", from, ignoreCase = true)
            if (at < 0) break
            val end = at + member.name.length + 1
            val whole = text.getOrNull(end)?.isLetterOrDigit() != true
            if (whole &&
                found.none { at <= it.first.last && it.first.first < end }
            ) {
                found += (at until end) to member.deviceId
            }
            from = end
        }
    }
    return found.sortedBy { it.first.first }
}

private fun MarkStyle.spanStyle(): SpanStyle = when (this) {
    MarkStyle.BOLD -> SpanStyle(fontWeight = FontWeight.Bold)
    MarkStyle.ITALIC -> SpanStyle(fontStyle = FontStyle.Italic)
    MarkStyle.STRIKE -> SpanStyle(textDecoration = TextDecoration.LineThrough)
    MarkStyle.CODE -> SpanStyle(fontFamily = FontFamily.Monospace)
}

/** The text of a bubble. A message this phone could not decrypt reads as a dimmed notice without links. */
@Composable
fun rememberMessageText(
    text: String,
    unreadable: Boolean,
    look: TextLook,
    mentionsAll: Boolean = false,
): AnnotatedString {
    val opener = LocalUriHandler.current
    return remember(text, unreadable, look, mentionsAll, opener) {
        if (unreadable) AnnotatedString(text) else styledText(text, look, mentionsAll, opener)
    }
}

/**
 * How many lines of a text show: all of them, or the first [maxLines] of a long text, which ends in an ellipsis and
 * tells [onCut] whether lines were left out. The cut layout stops at its last line, so a text of thousands of lines
 * costs no more than its first ones.
 */
class Fold(val maxLines: Int, val onCut: (Boolean) -> Unit) {
    companion object {
        val Open = Fold(Int.MAX_VALUE) {}
    }
}

/**
 * A bubble's text with its time and ticks. The foot shares the last line when the text leaves room for it, as for
 * "OK", and takes a line of its own under longer text. The decision rests on the width of the last line as laid
 * out, emoji included.
 */
@Composable
fun TextWithMeta(
    text: AnnotatedString,
    color: Color,
    unreadable: Boolean,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
    fold: Fold = Fold.Open,
    meta: @Composable () -> Unit,
) {
    val lastLayout = remember { arrayOfNulls<TextLayoutResult>(1) }
    val content = @Composable {
        Text(
            text,
            style = style,
            color = if (unreadable) MaterialTheme.colorScheme.onSurfaceVariant else color,
            fontStyle = if (unreadable) FontStyle.Italic else FontStyle.Normal,
            maxLines = fold.maxLines,
            overflow = if (fold.maxLines == Int.MAX_VALUE) TextOverflow.Clip else TextOverflow.Ellipsis,
            onTextLayout = { layout ->
                lastLayout[0] = layout
                fold.onCut(layout.hasVisualOverflow)
            },
        )
        meta()
    }
    Layout(content, modifier) { (textPart, metaPart), constraints ->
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
