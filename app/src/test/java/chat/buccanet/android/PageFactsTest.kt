package chat.buccanet.android

import org.junit.Assert.assertEquals
import org.junit.Test

class PageFactsTest {
    @Test
    fun openGraphTagsWinOverTheTitleInEitherAttributeOrder() {
        val html = """<html><head><title>Plain</title>
            <meta property="og:title" content="Buccanet &amp; friends">
            <meta content="Group chats" property="og:description">
            <meta name="og:image" content="/card.png"></head></html>"""
        assertEquals(PageFacts("Buccanet & friends", "Group chats", "/card.png"), pageFacts(html))
    }

    @Test
    fun aPageWithoutTagsGivesItsTitle() {
        assertEquals(PageFacts("Only a title", null, null), pageFacts("<title>Only a title</title>"))
    }
}
