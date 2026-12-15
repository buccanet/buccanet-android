package chat.buccanet.android

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import chat.buccanet.android.ui.RoomPreview
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The words a screen reader says for a room row's preview: a message of 16,000 characters reads as its first 100
 * and an ellipsis, never the whole text.
 */
@RunWith(AndroidJUnit4::class)
class RoomPreviewUiTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun aLongMessageReadsAsAShortPreview() {
        val long = "abcdefghij".repeat(1_600)
        val room = testRoom("long").copy(peer = "bob", lastMessage = testMessage("m", 2u, text = long))
        compose.setContent { RoomPreview(room) }
        val node = compose.onNodeWithTag("room-preview", useUnmergedTree = true).fetchSemanticsNode()
        val spoken = node.config.getOrNull(SemanticsProperties.Text).orEmpty().joinToString(" ") { it.text }
        assertTrue("the spoken preview is short: ${spoken.length} characters", spoken.length <= 101)
        assertEquals(long.take(100) + "…", spoken)
    }
}
