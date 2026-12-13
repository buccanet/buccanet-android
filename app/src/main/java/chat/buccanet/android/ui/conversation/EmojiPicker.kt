package chat.buccanet.android.ui.conversation

import android.content.Context
import androidx.compose.ui.platform.LocalContext
import android.graphics.Paint
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.ui.theme.SectionTitle
import chat.buccanet.android.ui.theme.Spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * One emoji of the catalogue and the words a search finds it by: its name and keywords in the language of the app, and
 * its Unicode name, lowercase and without accents.
 */
class Emoji(val glyph: String, val words: String)

/** A category of the catalogue, from the Unicode blocks its emoji come from. */
class EmojiCategory(@param:StringRes val title: Int, val emoji: List<Emoji>)

/** The blocks of each category, in the order the picker shows them. */
private val Blocks: List<Pair<Int, List<IntRange>>> = listOf(
    R.string.emoji_smileys to listOf(0x1F600..0x1F64F, 0x1F910..0x1F92F, 0x1F970..0x1F97A, 0x1FAE0..0x1FAE8),
    R.string.emoji_people to listOf(0x1F44A..0x1F450, 0x1F466..0x1F487, 0x1F90C..0x1F90F, 0x1F930..0x1F93E),
    R.string.emoji_nature to listOf(0x1F400..0x1F43F, 0x1F330..0x1F344, 0x1F98A..0x1F9AE),
    R.string.emoji_food to listOf(0x1F345..0x1F37F, 0x1F950..0x1F96F),
    R.string.emoji_activities to listOf(0x1F380..0x1F3CF, 0x26BD..0x26BE, 0x1F93F..0x1F94F),
    R.string.emoji_travel to listOf(0x1F680..0x1F6C5, 0x1F3D4..0x1F3F0),
    R.string.emoji_objects to listOf(0x1F4A1..0x1F4FF, 0x1F50A..0x1F53D, 0x231A..0x231B),
    R.string.emoji_symbols to listOf(0x2600..0x26FF, 0x2700..0x27BF, 0x1F493..0x1F49F),
)

/** Reads the catalogue of emoji this phone draws, each once, with their names, off the main thread. */
suspend fun loadEmoji(context: Context): List<EmojiCategory> = withContext(Dispatchers.IO) {
    val local = readEmojiWords(context)
    val paint = Paint()
    val seen = mutableSetOf<Int>()
    Blocks.map { (title, ranges) ->
        val emoji = ranges.flatMap { it.toList() }.filter(seen::add).mapNotNull { point ->
            val glyph = String(Character.toChars(point))
            val name = Character.getName(point) ?: return@mapNotNull null
            if (!paint.hasGlyph(glyph)) return@mapNotNull null
            Emoji(glyph, listOfNotNull(local[point], searchable(name)).joinToString(" "))
        }
        EmojiCategory(title, emoji)
    }
}

/**
 * Every emoji the phone draws, by category, with a search by name, and first the ones the person chose most and
 * latest. Choosing one reacts and closes the sheet; closing it without a choice reacts with nothing.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmojiPicker(onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val recent = remember { RecentEmoji(context.applicationContext) }
    val catalogue by produceState(emptyList<EmojiCategory>()) {
        val all = loadEmoji(context.applicationContext)
        val chosen =
            recent.top().map { glyph -> all.flatMap { it.emoji }.firstOrNull { it.glyph == glyph } ?: Emoji(glyph, "") }
        value = if (chosen.isEmpty()) all else listOf(EmojiCategory(R.string.emoji_recent, chosen)) + all
    }
    val pick = { glyph: String ->
        recent.used(glyph)
        onPick(glyph)
    }
    val query = rememberTextFieldState()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(Modifier.fillMaxWidth()) {
            OutlinedTextField(
                state = query,
                modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.L).testTag("emoji-search"),
                placeholder = { Text(stringResource(R.string.emoji_search)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_search), null) },
                lineLimits = androidx.compose.foundation.text.input.TextFieldLineLimits.SingleLine,
            )
            val words = searchable(query.text.toString().trim())
            val shown = remember(catalogue, words) { filtered(catalogue, words) }
            EmojiGrid(shown, pick)
        }
    }
}

private fun filtered(catalogue: List<EmojiCategory>, words: String): List<EmojiCategory> {
    if (words.isEmpty()) return catalogue
    val parts = words.split(' ').filter { it.isNotBlank() }
    return catalogue.map { category ->
        EmojiCategory(category.title, category.emoji.filter { emoji -> parts.all { it in emoji.words } })
    }.filter { it.emoji.isNotEmpty() }
}

@Composable
private fun EmojiGrid(categories: List<EmojiCategory>, onPick: (String) -> Unit) {
    LazyVerticalGrid(
        GridCells.Adaptive(48.dp),
        Modifier.fillMaxWidth().height(420.dp).padding(horizontal = Spacing.S),
    ) {
        categories.forEach { category ->
            item(span = { GridItemSpan(maxLineSpan) }, key = "title-${category.title}") {
                SectionTitle(stringResource(category.title))
            }
            items(category.emoji, key = { "${category.title}-${it.glyph}" }) { emoji ->
                Box(
                    Modifier.size(48.dp).clickable { onPick(emoji.glyph) }.testTag("emoji-${emoji.glyph}"),
                    contentAlignment = Alignment.Center,
                ) { Text(emoji.glyph, style = MaterialTheme.typography.headlineSmall) }
            }
        }
    }
}
