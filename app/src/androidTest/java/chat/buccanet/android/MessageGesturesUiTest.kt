package chat.buccanet.android

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import chat.buccanet.android.ui.Face
import chat.buccanet.android.ui.conversation.BubbleView
import chat.buccanet.android.ui.conversation.EverydayMessage
import chat.buccanet.android.ui.conversation.MessageGestures
import chat.buccanet.android.ui.conversation.MessageRow
import chat.buccanet.android.ui.conversation.TextLook
import chat.buccanet.android.ui.theme.BuccanetTheme
import chat.buccanet.android.ui.theme.Preset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import uniffi.buccanet_ffi.ChatMessage
import uniffi.buccanet_ffi.DeviceKind

/**
 * The gestures on a bubble: a long press opens its actions, a double tap reacts, a swipe to the right past the
 * threshold answers it and a short one does not.
 */
@RunWith(AndroidJUnit4::class)
class MessageGesturesUiTest {
    @get:Rule
    val compose = createComposeRule()

    private val seen = mutableListOf<String>()

    private val handlers = object : RecordingHandlers() {
        override fun onPress(message: ChatMessage, bounds: Rect) {
            seen += "press"
        }
        override fun onDoubleTap(message: ChatMessage) {
            seen += "double"
        }
        override fun onSwipeReply(message: ChatMessage) {
            seen += "reply"
        }
    }

    private fun show() {
        val message = testMessage("m", 3u, text = "Hold or swipe me")
        compose.setContent {
            BuccanetTheme(Preset.EVERYDAY) {
                val look = TextLook(Color.Blue)
                MessageGestures(message, handlers, highlighted = false) {
                    val row = MessageRow(message, firstInRun = true, lastInRun = true, day = null)
                    EverydayMessage(
                        row,
                        Face("Ada", DeviceKind.HUMAN, "ada"),
                        "10:00",
                        300.dp,
                        BubbleView(handlers, look, look),
                    )
                }
            }
        }
    }

    @Test
    fun aLongPressOpensTheActions() {
        show()
        compose.onNodeWithTag("message").performTouchInput { longClick() }
        compose.waitForIdle()
        assertEquals(listOf("press"), seen)
    }

    @Test
    fun aDoubleTapReacts() {
        show()
        compose.onNodeWithTag("message").performTouchInput { doubleClick() }
        compose.waitForIdle()
        assertEquals(listOf("double"), seen)
    }

    @Test
    fun aLongSwipeAnswersAndAShortOneDoesNot() {
        show()
        compose.onNodeWithTag("message").performTouchInput { swipeRight(startX = left + 10f, endX = left + 30f) }
        compose.waitForIdle()
        assertEquals(emptyList<String>(), seen)
        compose.onNodeWithTag("message").performTouchInput { swipeRight(startX = left + 10f, endX = left + 400f) }
        compose.waitForIdle()
        assertEquals(listOf("reply"), seen)
    }

    /** How far the bubble stands right of its place, in pixels. */
    private fun bubbleOffset(): Float {
        val place = compose.onNodeWithTag("message").getBoundsInRoot().left
        return (compose.onNodeWithTag("swipe-content", useUnmergedTree = true).getBoundsInRoot().left - place).value
    }

    @Test
    fun theBubbleComesBackAfterASwipeShortOfTheThreshold() {
        show()
        compose.onNodeWithTag("message").performTouchInput {
            down(Offset(left + 10f, centerY))
            moveBy(Offset(30f, 0f))
            moveBy(Offset(30f, 0f))
        }
        compose.waitForIdle()
        assertTrue("the bubble follows the finger", bubbleOffset() > 0f)
        compose.onNodeWithTag("message").performTouchInput { up() }
        compose.waitForIdle()
        assertEquals(0f, bubbleOffset(), 0.5f)
        assertEquals(emptyList<String>(), seen)
    }

    @Test
    fun theBubbleComesBackAfterASwipePastTheThreshold() {
        show()
        compose.onNodeWithTag("message").performTouchInput {
            down(Offset(left + 10f, centerY))
            repeat(8) { moveBy(Offset(60f, 0f)) }
        }
        compose.waitForIdle()
        assertTrue("the bubble follows the finger", bubbleOffset() > 0f)
        compose.onNodeWithTag("message").performTouchInput { up() }
        compose.waitForIdle()
        assertEquals(0f, bubbleOffset(), 0.5f)
        assertEquals(listOf("reply"), seen)
    }

    @Test
    fun theBubbleComesBackWhenTheGestureIsCancelled() {
        show()
        compose.onNodeWithTag("message").performTouchInput {
            down(Offset(left + 10f, centerY))
            repeat(4) { moveBy(Offset(40f, 0f)) }
            cancel()
        }
        compose.waitForIdle()
        assertEquals(0f, bubbleOffset(), 0.5f)
    }
}
