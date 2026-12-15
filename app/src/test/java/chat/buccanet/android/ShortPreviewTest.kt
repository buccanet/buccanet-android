package chat.buccanet.android

import chat.buccanet.android.ui.shortPreview
import org.junit.Assert.assertEquals
import org.junit.Test

/** A room row previews the first line of a text and at most about 100 characters, never the whole text. */
class ShortPreviewTest {
    @Test
    fun aShortLineStaysWhole() {
        assertEquals("See you at nine", shortPreview("  See you   at nine "))
    }

    @Test
    fun theFirstLineShowsAndAnEllipsisSaysMoreFollows() {
        assertEquals("Agenda…", shortPreview("Agenda\nOne\nTwo"))
    }

    @Test
    fun aLongTextIsCutAtAHundredCharacters() {
        val preview = shortPreview("a".repeat(16_000))
        assertEquals("a".repeat(100) + "…", preview)
    }

    @Test
    fun theCutNeverSplitsAnEmoji() {
        val family = "👨‍👩‍👧"
        assertEquals("ab$family…", shortPreview("ab$family" + "c".repeat(10), max = 3))
    }
}
