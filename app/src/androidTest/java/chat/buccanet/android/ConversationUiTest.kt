package chat.buccanet.android

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

/**
 * The rules of writing in a room, played on a device against the relay of the debug build: a draft belongs to its
 * room and comes back when the room opens again, and texts sent in a row keep the order they were written in.
 */
@RunWith(AndroidJUnit4::class)
class ConversationUiTest {
    val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(notificationsAllowed()).around(compose)

    private val newRoom = InstrumentationRegistry.getInstrumentation().targetContext.getString(R.string.home_new_room)

    private fun shows(matcher: SemanticsMatcher) =
        compose.onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private fun message(text: String) = hasTestTag("message") and hasAnyDescendant(hasText(text, substring = true))

    private fun onboard() {
        compose.waitUntil(30_000) { shows(hasTestTag("start")) || shows(hasText(newRoom)) }
        if (shows(hasTestTag("start"))) {
            compose.onNodeWithTag("name").performTextInput("Draft Tester")
            compose.onNodeWithTag("start").performClick()
        }
        compose.waitUntil(20_000) { shows(hasText(newRoom)) }
    }

    private fun createRoom(title: String) {
        compose.onNodeWithTag("new-room").performClick()
        compose.waitUntil(10_000) { shows(hasTestTag("room-title")) }
        compose.onNodeWithTag("room-title").performTextReplacement(title)
        compose.waitUntil(5_000) { shows(hasTestTag("room-title") and hasText(title)) }
        compose.onNodeWithTag("create-room").performClick()
        compose.waitUntil(15_000) { shows(hasTestTag("composer")) }
    }

    private fun back() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitUntil(10_000) { shows(hasText(newRoom)) }
    }

    private fun open(title: String) {
        compose.onAllNodes(hasTestTag("room") and hasText(title, substring = true)).onFirst().performClick()
        compose.waitUntil(15_000) { shows(hasTestTag("composer")) }
    }

    @Test
    fun aDraftStaysWithItsRoom() {
        val stamp = System.currentTimeMillis().toString().takeLast(5)
        onboard()
        createRoom("Drafts $stamp")
        compose.onNodeWithTag("composer").performTextReplacement("Half written\nsecond line")
        back()
        compose.waitUntil(5_000) { shows(hasTestTag("room-draft")) }
        createRoom("Other $stamp")
        assertEquals("", composerText())
        back()
        open("Drafts $stamp")
        assertEquals("Half written\nsecond line", composerText())
    }

    @Test
    fun textsSentInARowKeepTheirOrder() {
        onboard()
        createRoom("Order ${System.currentTimeMillis().toString().takeLast(5)}")
        val texts = listOf("first in a row", "second in a row", "third in a row")
        texts.forEach { text ->
            compose.onNodeWithTag("composer").performTextReplacement(text)
            compose.onNodeWithTag("send").performClick()
        }
        compose.waitUntil(15_000) { texts.all { shows(message(it)) } }
        val tops = texts.map { text ->
            compose.onAllNodes(message(text), useUnmergedTree = true).onFirst().fetchSemanticsNode().boundsInRoot.top
        }
        assertTrue("texts show in the order they were sent: $tops", tops == tops.sorted())
        assertEquals("", composerText())
    }

    private fun composerText(): String {
        val node = compose.onNodeWithTag("composer").fetchSemanticsNode()
        return node.config[SemanticsProperties.EditableText].text
    }
}
