package chat.buccanet.android.ui.conversation

import org.junit.Assert.assertEquals
import org.junit.Test

class LinksTest {
    private fun targets(text: String) = findLinks(text).map { it.target }

    private fun spans(text: String) = findLinks(text).map { text.substring(it.start, it.end) }

    @Test
    fun sentencePunctuationStaysOutOfAWebAddress() {
        assertEquals(listOf("https://buccanet.com/docs"), spans("Read https://buccanet.com/docs."))
        assertEquals(listOf("https://buccanet.com"), spans("Is it https://buccanet.com?"))
        assertEquals(listOf("https://buccanet.com"), spans("(see https://buccanet.com)"))
        val wiki = "https://en.wikipedia.org/wiki/Rust_(language)"
        assertEquals(listOf(wiki), spans("$wiki!"))
    }

    @Test
    fun aBareWwwAddressOpensOverHttps() {
        assertEquals(listOf("https://www.buccanet.com"), targets("Go to www.buccanet.com, then sign in"))
    }

    @Test
    fun emailsAndPhonesBecomeTheirOwnLinks() {
        assertEquals(listOf("mailto:ada@buccanet.com"), targets("Write to ada@buccanet.com."))
        assertEquals(listOf("tel:+33612345678"), targets("Call +33 6 12 34 56 78 tonight"))
    }

    @Test
    fun datesPricesAndPlainTextStayText() {
        assertEquals(emptyList<String>(), targets("On 2026-12-11 it cost 1250 euros, see you at 10:30"))
        assertEquals(emptyList<String>(), targets("Nothing to open here."))
    }
}
