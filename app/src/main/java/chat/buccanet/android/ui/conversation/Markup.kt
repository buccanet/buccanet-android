package chat.buccanet.android.ui.conversation

/** The four styles a message's text may carry, each with the character that marks it. */
enum class MarkStyle(val marker: Char) { BOLD('*'), ITALIC('_'), STRIKE('~'), CODE('`') }

/** A styled stretch of the text as shown, end excluded. */
data class StyledSpan(val start: Int, val end: Int, val style: MarkStyle)

/** A message's text with its markers taken out, and where each style applies in what remains. */
data class Markup(val visible: String, val spans: List<StyledSpan>)

private val Markers = MarkStyle.entries.associateBy { it.marker }

/** A marker opens where a word starts: at the start of the text, or after a space or an opening punctuation. */
private fun opensAt(text: String, index: Int): Boolean {
    val before = text.getOrNull(index - 1)
    val after = text.getOrNull(index + 1) ?: return false
    val boundary = before == null || before.isWhitespace() || before in "([{\"'«"
    return boundary && !after.isWhitespace() && after != text[index]
}

/** A marker closes where a word ends: before the end of the text, a space or a punctuation mark. */
private fun closesAt(text: String, index: Int): Boolean {
    val before = text.getOrNull(index - 1) ?: return false
    val after = text.getOrNull(index + 1)
    return !before.isWhitespace() && (after == null || after.isWhitespace() || !after.isLetterOrDigit())
}

/** Where the marker opened at [open] closes on the same line, or -1. */
private fun closingOf(text: String, open: Int): Int {
    val marker = text[open]
    var index = open + 1
    while (index < text.length && text[index] != '\n') {
        if (text[index] == marker && index > open + 1 && closesAt(text, index)) return index
        index++
    }
    return -1
}

/**
 * Reads `*bold*`, `_italic_`, `~strike~` and `` `code` `` the way every Buccanet app does. A marker counts only at the
 * edge of a word and closes on the same line, so `2*3*4`, `snake_case_name` and a lone `*` stay as written. Code takes
 * its content literally; the other styles nest.
 */
fun parseMarkup(text: String, literal: List<IntRange> = emptyList()): Markup {
    val visible = StringBuilder()
    val spans = mutableListOf<StyledSpan>()
    Parser(text, literal, visible, spans).parse(0, text.length)
    return Markup(visible.toString(), spans.sortedBy { it.start })
}

/** Walks the text once; [literal] ranges, such as web addresses, are copied as written. */
private class Parser(
    val text: String,
    val literal: List<IntRange>,
    val out: StringBuilder,
    val spans: MutableList<StyledSpan>,
) {
    fun parse(from: Int, to: Int) {
        var index = from
        while (index < to) {
            val kept = literal.firstOrNull { index in it }
            if (kept != null) {
                val end = minOf(kept.last + 1, to)
                out.append(text, index, end)
                index = end
                continue
            }
            index = styled(index, to)
        }
    }

    /** Takes the style opening at [index] and returns where the text goes on, or copies one character. */
    private fun styled(index: Int, to: Int): Int {
        val style = Markers[text[index]]
        val close = if (style != null && opensAt(text, index)) closingOf(text, index) else -1
        val crossesLiteral = close >= 0 && literal.any { close in it }
        if (style == null || close < 0 || close >= to || crossesLiteral) {
            out.append(text[index])
            return index + 1
        }
        val start = out.length
        if (style == MarkStyle.CODE) out.append(text, index + 1, close) else parse(index + 1, close)
        spans += StyledSpan(start, out.length, style)
        return close + 1
    }
}
