package chat.buccanet.android.ui.conversation

import org.junit.Assert.assertEquals
import org.junit.Test

class RecentEmojiTest {
    private val day = 86_400_000L

    @Test
    fun whatThePersonUsesNowComesBeforeABurstLongAgo() {
        val now = 100 * day
        val uses = listOf(
            EmojiUse("🎉", count = 20, lastMs = now - 60 * day),
            EmojiUse("👍🏽", count = 3, lastMs = now - day / 2),
            EmojiUse("❤️", count = 1, lastMs = now),
        )
        assertEquals(listOf("👍🏽", "❤️", "🎉"), rankedEmoji(uses, now, most = 3))
        assertEquals(listOf("👍🏽"), rankedEmoji(uses, now, most = 1))
    }
}
