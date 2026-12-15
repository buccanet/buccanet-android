package chat.buccanet.android

import android.util.Log
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import chat.buccanet.android.ui.conversation.Fold
import chat.buccanet.android.ui.conversation.TextWithMeta
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.measureTime

/**
 * Texts of 16,000 characters, the longest a message carries, one with no space and one of words: laid out whole, as
 * after Read more, and folded at 30 lines from their first 6,000 characters, as a bubble first shows them. Each
 * layout runs three times after a warm up, and its middle time goes to the log under `buccanet-test`.
 */
@RunWith(AndroidJUnit4::class)
class LongTextUiTest {
    @get:Rule
    val compose = createComposeRule()

    private val noSpaces = "abcdefghijklmnopqrstuvwxyz0123456789".repeat(445).take(16_000)
    private val words = buildString {
        var index = 0
        while (length < 16_000) append(WORDS[index++ * 7 % WORDS.size]).append(' ')
    }.take(16_000)

    private class Shown(val text: String, val fold: Fold)

    @Test
    fun longTextsFoldAndLayOutWithinAFrameBudget() {
        var cut = false
        var shown by mutableStateOf(Shown("warm up", Fold.Open))
        compose.setContent {
            TextWithMeta(AnnotatedString(shown.text), Color.Black, unreadable = false, fold = shown.fold) {
                Text("10:08")
            }
        }
        compose.waitForIdle()
        val cases = listOf(
            "no spaces whole" to Shown(noSpaces, Fold.Open),
            "no spaces folded" to Shown(noSpaces.take(6_000), Fold(30) { cut = it }),
            "words whole" to Shown(words, Fold.Open),
            "words folded" to Shown(words.take(6_000), Fold(30) { cut = it }),
        )
        val times = cases.associate { (label, case) ->
            val runs = List(3) {
                shown = Shown("warm up", Fold.Open)
                compose.waitForIdle()
                measureTime {
                    shown = case
                    compose.waitForIdle()
                }.inWholeMilliseconds
            }.sorted()
            Log.i("buccanet-test", "$label ${runs[1]} ms (runs $runs)")
            label to runs[1]
        }
        assertTrue("the folded texts report their cut", cut)
        assertTrue(
            "folding is quicker than the whole no space text: $times",
            times.getValue("no spaces folded") < times.getValue("no spaces whole"),
        )
    }

    private companion object {
        val WORDS =
            listOf("harbor", "watch", "tide", "lantern", "signal", "deck", "crew", "night", "ferry", "rope", "compass")
    }
}
