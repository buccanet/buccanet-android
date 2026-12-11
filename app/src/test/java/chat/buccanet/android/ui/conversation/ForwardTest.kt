package chat.buccanet.android.ui.conversation

import chat.buccanet.android.chatMessage
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.buccanet_ffi.AttachmentKind
import uniffi.buccanet_ffi.AttachmentView
import uniffi.buccanet_ffi.TransferState

class ForwardTest {
    private fun photo(state: TransferState) = AttachmentView(
        id = "p", kind = AttachmentKind.IMAGE, mime = "image/jpeg", name = null, size = 10u, width = 4u, height = 3u,
        durationMs = null, waveform = ByteArray(0), state = state, done = 0u, total = 1u,
    )

    @Test
    fun anotherMembersPhotoForwardsOnceThePhoneHoldsIt() {
        val received = chatMessage("a", 1u)
        assertTrue(attachmentsHere(received.copy(attachments = listOf(photo(TransferState.READY)))))
        assertFalse(attachmentsHere(received.copy(attachments = listOf(photo(TransferState.DOWNLOADING)))))
        assertFalse(attachmentsHere(received.copy(attachments = listOf(photo(TransferState.FAILED)))))
    }

    @Test
    fun thePersonsOwnPhotosAndPlainTextsAlwaysForward() {
        val own = chatMessage("b", 2u, own = true).copy(attachments = listOf(photo(TransferState.UPLOADING)))
        assertTrue(attachmentsHere(own))
        assertTrue(attachmentsHere(chatMessage("c", 3u)))
    }
}
