package chat.buccanet.android.ui.conversation

import android.content.Context
import chat.buccanet.android.R
import java.text.Normalizer
import java.util.Locale

/** Accents and other combining marks, which a search ignores. */
private val Marks = Regex("\\p{Mn}+")

/** Text as a search compares it: lowercase and without accents, so "tete" finds "tête". */
fun searchable(text: String): String = Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFD)
    .replace(Marks, "")

/**
 * Reads the lines of res/raw/emoji_words.tsv, which build-emoji-words.py writes: a code point in hexadecimal, the
 * emoji's name, then its keywords separated by |. Each emoji maps to its name and keywords as a search reads them.
 */
fun parseEmojiWords(lines: Sequence<String>): Map<Int, String> = lines
    .filter { it.isNotBlank() && !it.startsWith("#") }
    .mapNotNull { line ->
        val parts = line.split('\t')
        val point = parts.first().toIntOrNull(radix = 16) ?: return@mapNotNull null
        point to searchable(parts.drop(1).joinToString(" ").replace('|', ' '))
    }
    .toMap()

/** The names and keywords of the emoji in the language the app shows, French for a phone in French. */
fun readEmojiWords(context: Context): Map<Int, String> =
    context.resources.openRawResource(R.raw.emoji_words).bufferedReader().useLines(::parseEmojiWords)
