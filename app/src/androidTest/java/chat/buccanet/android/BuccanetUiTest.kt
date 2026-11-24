package chat.buccanet.android

import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Drives the app on a device or emulator against the relay on the host (10.0.2.2:8758). */
@RunWith(AndroidJUnit4::class)
class BuccanetUiTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private fun onboard(name: String) {
        compose.waitUntil(15_000) { compose.onAllNodes(hasText("Start chatting")).fetchSemanticsNodes().isNotEmpty() || compose.onAllNodes(hasText("New room")).fetchSemanticsNodes().isNotEmpty() }
        if (compose.onAllNodes(hasText("Start chatting")).fetchSemanticsNodes().isNotEmpty()) {
            compose.onNodeWithTag("name").performTextInput(name)
            compose.onNodeWithTag("start").performClick()
        }
        compose.waitUntil(20_000) { compose.onAllNodes(hasText("New room")).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun createRoomAndSend() {
        onboard("Android Tester")
        compose.onNodeWithTag("new-room").performClick()
        compose.onNodeWithTag("room-title").performTextInput("Android room")
        compose.onNodeWithTag("create-room").performClick()
        compose.waitUntil(15_000) { compose.onAllNodes(hasText("Send")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("composer").performTextInput("Hello from Android")
        compose.onNodeWithTag("send").performClick()
        compose.waitUntil(15_000) { compose.onAllNodes(hasText("Hello from Android")).fetchSemanticsNodes().isNotEmpty() }
    }

    /**
     * Joins a room created elsewhere from the `invite` instrumentation argument, waits for the
     * room whose title contains `room` and for the notice that its history arrived, opens it and
     * replies. Skipped without an invite. `am instrument` splits arguments on spaces, so `room`
     * is a single word of the title.
     */
    @Test
    fun joinByLinkAndReply() {
        val arguments = InstrumentationRegistry.getArguments()
        val invite = arguments.getString("invite") ?: return
        val room = requireNotNull(arguments.getString("room")) { "room is required with invite" }
        onboard("Android")
        compose.onNodeWithTag("join").performClick()
        compose.onNodeWithTag("invite-link").performTextInput(invite)
        compose.onNodeWithTag("ask-join").performClick()
        // A clickable row merges its texts into its own semantics.
        val row = hasTestTag("room") and hasText(room, substring = true)
        compose.waitUntil(30_000) { compose.onAllNodes(row).fetchSemanticsNodes().isNotEmpty() }
        compose.waitUntil(20_000) { compose.onAllNodes(hasText("earlier message", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodes(row)[0].performClick()
        compose.onNodeWithTag("composer").performTextInput("Android read your history")
        compose.onNodeWithTag("send").performClick()
        compose.waitUntil(15_000) { compose.onAllNodes(hasText("Android read your history")).fetchSemanticsNodes().isNotEmpty() }
    }
}
