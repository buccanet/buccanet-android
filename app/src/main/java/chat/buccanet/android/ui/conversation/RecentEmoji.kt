package chat.buccanet.android.ui.conversation

import android.content.Context

/** How often and how lately one emoji was chosen. */
data class EmojiUse(val glyph: String, val count: Int, val lastMs: Long)

/** A day, the unit in which an emoji's uses fade. */
private const val DAY_MS = 86_400_000L

/**
 * The emoji the person chose most and latest first: each one's count, divided by one plus the days since its last use,
 * so a burst long ago gives way to what the person uses now. The glyph is kept whole, skin tone included.
 */
fun rankedEmoji(uses: List<EmojiUse>, nowMs: Long, most: Int): List<String> =
    uses.sortedByDescending { it.count / (1.0 + (nowMs - it.lastMs).coerceAtLeast(0) / DAY_MS.toDouble()) }
        .take(most)
        .map { it.glyph }

/** The emoji the person chose, kept on this phone, one line per glyph: the glyph, its count and its last use. */
class RecentEmoji(context: Context) {
    private val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    private fun uses(): List<EmojiUse> = prefs.getString(KEY, "").orEmpty().lines().mapNotNull { line ->
        val parts = line.split('\t')
        if (parts.size != 3) return@mapNotNull null
        EmojiUse(parts[0], parts[1].toIntOrNull() ?: return@mapNotNull null, parts[2].toLongOrNull() ?: 0L)
    }

    /** Counts one more use of [glyph] now. */
    fun used(glyph: String, nowMs: Long = System.currentTimeMillis()) {
        val others = uses().filterNot { it.glyph == glyph }
        val count = (uses().firstOrNull { it.glyph == glyph }?.count ?: 0) + 1
        val kept = (others + EmojiUse(glyph, count, nowMs)).sortedByDescending { it.lastMs }.take(KEPT)
        prefs.edit().putString(KEY, kept.joinToString("\n") { "${it.glyph}\t${it.count}\t${it.lastMs}" }).apply()
    }

    /** The emoji to offer first. */
    fun top(nowMs: Long = System.currentTimeMillis()): List<String> = rankedEmoji(uses(), nowMs, SHOWN)

    private companion object {
        const val FILE = "emoji"
        const val KEY = "uses"
        const val KEPT = 64
        const val SHOWN = 16
    }
}
