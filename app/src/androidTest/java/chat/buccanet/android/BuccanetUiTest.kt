package chat.buccanet.android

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

    /** Joins a room created elsewhere from the `invite` instrumentation argument, then replies. */
    @Test
    fun joinByLinkAndReply() {
        val invite = InstrumentationRegistry.getArguments().getString("invite") ?: return
        onboard("Android")
        compose.onNodeWithTag("join").performClick()
        compose.onNodeWithTag("invite-link").performTextInput(invite)
        compose.onNodeWithTag("ask-join").performClick()
        compose.waitUntil(30_000) { compose.onAllNodes(hasText("Cross platform")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Cross platform").performClick()
        compose.waitUntil(20_000) { compose.onAllNodes(hasText("Before Android joined")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("composer").performTextInput("Android read your history")
        compose.onNodeWithTag("send").performClick()
        compose.waitUntil(15_000) { compose.onAllNodes(hasText("Android read your history")).fetchSemanticsNodes().isNotEmpty() }
    }
}
