package chat.buccanet.android.ui.conversation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EmojiWordsTest {
    @Test
    fun aFrenchNameAndItsKeywordsAreFoundWithoutTheirAccents() {
        val words = parseEmojiWords(
            sequenceOf(
                "# Emoji names and keywords from Emojibase",
                "1F60E\tvisage avec lunettes de soleil\tcool|lunettes de soleil|posé|tranquille",
                "1F680\tfusée\tdécollage|espace",
                "",
            ),
        )
        assertEquals(setOf(0x1F60E, 0x1F680), words.keys)
        assertTrue("fusee" in words.getValue(0x1F680))
        assertTrue("decollage" in words.getValue(0x1F680))
        assertTrue(searchable("Posé") in words.getValue(0x1F60E))
    }
}
