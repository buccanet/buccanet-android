package chat.buccanet.android

import chat.buccanet.android.ui.conversation.characters
import chat.buccanet.android.ui.conversation.counterShown
import chat.buccanet.android.ui.conversation.counterWords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/** The composer counts characters as the core does and shows its counter in the last 500 before the limit. */
class TextLimitTest {
    @Test
    fun anEmojiCountsAsOneCharacterAsTheCoreCountsIt() {
        assertEquals(3, "a😀b".characters())
    }

    @Test
    fun theCounterShowsInTheLastFiveHundredCharacters() {
        assertFalse(counterShown(15_499, 16_000))
        assertTrue(counterShown(15_500, 16_000))
        assertTrue(counterShown(16_000, 16_000))
    }

    @Test
    fun theCounterGroupsNumbersAsTheLanguageDoes() {
        assertEquals("15,620 / 16,000", counterWords(15_620, 16_000, Locale.US))
        assertEquals("15 620 / 16 000", counterWords(15_620, 16_000, Locale.FRANCE))
    }
}
