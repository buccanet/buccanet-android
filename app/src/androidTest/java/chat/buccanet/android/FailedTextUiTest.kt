package chat.buccanet.android

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import chat.buccanet.android.ui.Face
import androidx.compose.ui.graphics.Color
import chat.buccanet.android.ui.conversation.BubbleView
import chat.buccanet.android.ui.conversation.EverydayMessage
import chat.buccanet.android.ui.conversation.TextLook
import chat.buccanet.android.ui.conversation.MessageHandlers
import chat.buccanet.android.ui.conversation.MessageRow
import chat.buccanet.android.ui.theme.BuccanetTheme
import chat.buccanet.android.ui.theme.Preset
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import uniffi.buccanet_ffi.ChatMessage
import uniffi.buccanet_ffi.Delivery
import uniffi.buccanet_ffi.DeviceKind

/**
 * A text the relay refused keeps its words in its bubble and offers Retry and Discard on it, each acting on that
 * text alone. A text still on the phone or sent offers neither.
 */
@RunWith(AndroidJUnit4::class)
class FailedTextUiTest {
    @get:Rule
    val compose = createComposeRule()

    private fun mine(delivery: Delivery, seq: ULong = 0u) =
        testMessage("text-$delivery", seq, own = true, text = "Refused words stay here")
            .copy(delivery = delivery, failure = if (delivery == Delivery.FAILED) "refused" else null)

    private fun show(message: ChatMessage, handlers: MessageHandlers) {
        compose.setContent {
            BuccanetTheme(Preset.EVERYDAY) {
                val row = MessageRow(message, firstInRun = true, lastInRun = true, day = null)
                val look = TextLook(Color.Blue)
                EverydayMessage(row, Face("Pixel", DeviceKind.HUMAN, "me"), "10:00", 300.dp, BubbleView(handlers, look, look))
            }
        }
    }

    @Test
    fun aRefusedTextOffersRetryAndDiscard() {
        val acted = mutableListOf<String>()
        val handlers = object : RecordingHandlers() {
            override fun onRetry(message: ChatMessage) { acted += "retry ${message.id}" }
            override fun onDiscard(message: ChatMessage) { acted += "discard ${message.id}" }
        }
        show(mine(Delivery.FAILED), handlers)
        compose.onNodeWithText("Refused words stay here").assertExists()
        compose.onNodeWithTag("retry-message").performClick()
        compose.onNodeWithTag("discard-message").performClick()
        assertEquals(listOf("retry text-FAILED", "discard text-FAILED"), acted)
    }

    @Test
    fun aTextOnItsWayOffersNoRetry() {
        show(mine(Delivery.PENDING), RecordingHandlers())
        compose.onAllNodes(hasTestTag("failed")).assertCountEquals(0)
        compose.onAllNodesWithTag("tick").assertCountEquals(1)
    }
}
