package chat.buccanet.android

import chat.buccanet.android.ui.conversation.MarkStyle
import chat.buccanet.android.ui.conversation.StyledSpan
import chat.buccanet.android.ui.conversation.parseMarkup
import org.junit.Assert.assertEquals
import org.junit.Test

class MarkupTest {
    @Test
    fun eachMarkerStylesTheWordsBetweenAndLeavesThemOut() {
        val markup = parseMarkup("a *bold* _it_ ~gone~ `x*y*z`")
        assertEquals("a bold it gone x*y*z", markup.visible)
        assertEquals(
            listOf(
                StyledSpan(2, 6, MarkStyle.BOLD),
                StyledSpan(7, 9, MarkStyle.ITALIC),
                StyledSpan(10, 14, MarkStyle.STRIKE),
                StyledSpan(15, 20, MarkStyle.CODE),
            ),
            markup.spans,
        )
    }

    @Test
    fun markersInsideWordsStayAsWritten() {
        listOf("2*3*4", "snake_case_name", "a * b * c", "**", "*open", "mail_me@x.fr_").forEach {
            assertEquals(it, parseMarkup(it).visible)
            assertEquals(emptyList<StyledSpan>(), parseMarkup(it).spans)
        }
    }

    @Test
    fun stylesNestAndStopAtTheEndOfALine() {
        val nested = parseMarkup("*bold _and it_*")
        assertEquals("bold and it", nested.visible)
        assertEquals(setOf(MarkStyle.BOLD, MarkStyle.ITALIC), nested.spans.map { it.style }.toSet())
        assertEquals("*a\nb*", parseMarkup("*a\nb*").visible)
    }

    @Test
    fun punctuationAfterAClosingMarkerKeepsTheStyle() {
        val markup = parseMarkup("This is *done*.")
        assertEquals("This is done.", markup.visible)
        assertEquals(listOf(StyledSpan(8, 12, MarkStyle.BOLD)), markup.spans)
    }
}
