package chat.buccanet.android

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import chat.buccanet.android.ui.viewer.clampedOffset
import chat.buccanet.android.ui.viewer.zoomedOffset
import chat.buccanet.android.ui.wallpaper.BubbleColour
import chat.buccanet.android.ui.wallpaper.TEXT_CONTRAST
import chat.buccanet.android.ui.wallpaper.contrastRatio
import chat.buccanet.android.ui.wallpaper.inkFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContrastTest {
    @Test
    fun blackOnWhiteIsTwentyOneToOne() {
        assertEquals(21.0, contrastRatio(Color.Black, Color.White), 0.01)
        assertEquals(1.0, contrastRatio(Color.Red, Color.Red), 0.01)
    }

    @Test
    fun everyBubbleColourReadsWithItsInkInBothThemes() {
        BubbleColour.entries.filter { it != BubbleColour.DEFAULT }.forEach { colour ->
            listOf(colour.light, colour.dark).forEach { fill ->
                val ratio = contrastRatio(inkFor(fill), fill)
                assertTrue("${colour.id} reads at $ratio", ratio >= TEXT_CONTRAST)
            }
        }
    }

    @Test
    fun everyAuthorTintReadsOnTheConversationInEveryPreset() {
        chat.buccanet.android.ui.theme.Preset.entries.forEach { preset ->
            listOf(false, true).forEach { dark ->
                val palette = chat.buccanet.android.ui.theme.palette(preset, dark)
                palette.accents.tints.forEach { tint ->
                    val ratio = contrastRatio(tint.ink, palette.scheme.background)
                    assertTrue("$preset dark=$dark ink ${tint.ink} reads at $ratio", ratio >= TEXT_CONTRAST)
                }
            }
        }
    }

    @Test
    fun theSuccessStateReadsOnTheGroundInEveryPreset() {
        chat.buccanet.android.ui.theme.Preset.entries.forEach { preset ->
            listOf(false, true).forEach { dark ->
                val palette = chat.buccanet.android.ui.theme.palette(preset, dark)
                val ratio = contrastRatio(palette.accents.success, palette.scheme.background)
                assertTrue("$preset dark=$dark success reads at $ratio", ratio >= TEXT_CONTRAST)
            }
        }
    }

    @Test
    fun aZoomKeepsThePointUnderTheFingersAndTheImageInsideItsFrame() {
        assertEquals(Offset(-50f, 0f), zoomedOffset(Offset.Zero, Offset(50f, 0f), 2f))
        val frame = androidx.compose.ui.geometry.Size(100f, 200f)
        assertEquals(Offset(50f, -100f), clampedOffset(Offset(500f, -500f), 2f, frame))
        assertEquals(Offset.Zero, clampedOffset(Offset(30f, 30f), 1f, frame))
    }
}
