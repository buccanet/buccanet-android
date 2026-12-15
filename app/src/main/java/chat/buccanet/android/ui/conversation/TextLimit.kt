package chat.buccanet.android.ui.conversation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.intl.Locale as ComposeLocale
import androidx.compose.ui.unit.Dp
import java.text.NumberFormat
import java.util.Locale

/** The counter shows once the text comes this close to the limit. */
const val COUNTER_WINDOW = 500

/** The length of a text as the core counts it: in characters, a pair of UTF-16 units making one. */
fun CharSequence.characters(): Int = Character.codePointCount(this, 0, length)

/** True once a text of [count] characters is within [COUNTER_WINDOW] of the limit [max]. */
fun counterShown(count: Int, max: Int): Boolean = count >= max - COUNTER_WINDOW

/** The counter's words, such as `15,620 / 16,000`, grouped as the person's language groups numbers. */
fun counterWords(count: Int, max: Int, locale: Locale): String {
    val numbers = NumberFormat.getIntegerInstance(locale)
    return "${numbers.format(count)} / ${numbers.format(max)}"
}

/**
 * Keeps the composer's text within [max] characters, the core's limit. A key typed at the limit does nothing; text
 * pasted or committed past it is cut at the limit, and [onCut] tells the person. A text over the limit already, as
 * an older draft, may still shrink.
 */
class TextLimit(val max: Int, private val onCut: () -> Unit) : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        val text = asCharSequence()
        val count = text.characters()
        val over = count - max
        if (over <= 0 || changes.changeCount == 0 || count <= originalText.characters()) return
        val range = changes.getRange(changes.changeCount - 1)
        val inserted = text.subSequence(range.min, range.max).characters()
        if (inserted <= 1) {
            revertAllChanges()
            return
        }
        val kept = (inserted - over).coerceAtLeast(0)
        val end = Character.offsetByCodePoints(text, range.min, kept)
        replace(end, range.max, "")
        onCut()
    }
}

/** The quiet count beside Send in the last [COUNTER_WINDOW] characters before the limit. */
@Composable
fun LimitCounter(composition: Composition, height: Dp, lift: Dp) {
    val max = composition.limit.max
    val count = composition.input.text.characters()
    if (!counterShown(count, max)) return
    val locale = ComposeLocale.current.platformLocale
    Box(Modifier.padding(bottom = lift).height(height), contentAlignment = Alignment.Center) {
        Text(
            counterWords(count, max, locale),
            Modifier.testTag("text-counter"),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
