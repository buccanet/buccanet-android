package chat.buccanet.android

import chat.buccanet.android.media.VoiceItem
import chat.buccanet.android.ui.voice.clock
import chat.buccanet.android.ui.voice.levelsOf
import chat.buccanet.android.ui.voice.nextVoice
import chat.buccanet.android.ui.voice.speedWords
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import uniffi.buccanet_ffi.AttachmentKind
import uniffi.buccanet_ffi.AttachmentView
import uniffi.buccanet_ffi.TransferState

class VoiceQueueTest {
    private fun voice(id: String) = AttachmentView(
        id = id, kind = AttachmentKind.VOICE, mime = "audio/ogg", name = null, size = 10u, width = null, height = null,
        durationMs = 4_000u, waveform = ByteArray(64), state = TransferState.READY, done = 1u, total = 1u,
    )

    private fun withVoice(id: String, seq: ULong) = chatMessage(id, seq).copy(attachments = listOf(voice("v-$id")))

    private fun item(messageId: String) = VoiceItem("r", messageId, "v-$messageId", File("x"))

    @Test
    fun theNextVoiceMessageFollowsInSeqOrderSkippingTexts() {
        val messages = listOf(withVoice("c", 5u), withVoice("a", 1u), chatMessage("b", 3u))
        val next = nextVoice(messages, item("a"))
        assertEquals("c", next?.first?.id)
        assertEquals("v-c", next?.second?.id)
        assertNull(nextVoice(messages, item("c")))
        assertNull(nextVoice(messages, item("gone")))
    }

    @Test
    fun timesAndSpeedsReadAsTheyShow() {
        assertEquals("0:04", clock(4_200))
        assertEquals("12:05", clock(725_000))
        assertEquals("1:00:00", clock(3_600_000))
        assertEquals("1×", speedWords(1f))
        assertEquals("1.5×", speedWords(1.5f))
        assertEquals(listOf(0f, 1f), levelsOf(byteArrayOf(0, 255.toByte())))
    }
}
