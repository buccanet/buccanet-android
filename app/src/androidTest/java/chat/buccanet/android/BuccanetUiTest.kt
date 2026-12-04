package chat.buccanet.android

import androidx.compose.ui.test.SemanticsMatcher
import android.view.KeyEvent
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

/**
 * Drives the app on a device or emulator against a protocol v2 relay on the host: 10.0.2.2:8758,
 * or the address the debug build took from `-Pbuccanet.relay`.
 */
@RunWith(AndroidJUnit4::class)
class BuccanetUiTest {
    val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(notificationsAllowed()).around(compose)

    private fun shows(matcher: SemanticsMatcher) = compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()

    private fun onboard(name: String) {
        compose.waitUntil(30_000) { shows(hasText("Start chatting")) || shows(hasText("New room")) }
        if (shows(hasText("Start chatting"))) {
            compose.onNodeWithTag("name").performTextInput(name)
            compose.onNodeWithTag("start").performClick()
        }
        compose.waitUntil(20_000) { shows(hasText("New room")) }
    }

    @Test
    fun createRoomAndSend() {
        onboard("Android Tester")
        compose.onNodeWithTag("new-room").performClick()
        compose.onNodeWithTag("room-title").performTextInput("Android room")
        compose.onNodeWithTag("create-room").performClick()
        compose.waitUntil(15_000) { shows(hasTestTag("composer")) }
        compose.onNodeWithTag("composer").performTextInput("Hello from Android")
        compose.onNodeWithTag("send").performClick()
        compose.waitUntil(15_000) { shows(hasText("Hello from Android")) }
    }

    /**
     * Opens Add a friend from the Contacts tab and leaves it twice, by its top bar's back arrow and
     * by the system Back key: each time the Contacts tab is the one selected.
     */
    @Test
    fun backFromAddFriendReturnsToContacts() {
        onboard("Android Tester")
        val contacts = hasTestTag("tab-contacts") and isSelected()
        compose.onNodeWithTag("tab-contacts").performClick()
        compose.onNodeWithTag("add-friend").performClick()
        compose.waitUntil(10_000) { shows(hasTestTag("friend-input")) }
        compose.onNodeWithContentDescription("Back to contacts").performClick()
        compose.waitUntil(10_000) { shows(contacts) && shows(hasTestTag("add-friend")) }
        compose.onNodeWithTag("add-friend").performClick()
        compose.waitUntil(10_000) { shows(hasTestTag("friend-input")) }
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        compose.waitUntil(10_000) { shows(contacts) && shows(hasTestTag("add-friend")) }
    }

    /**
     * Joins a room created elsewhere from the `invite` instrumentation argument, waits for the
     * room whose title contains `room` and for the notice that its history arrived, opens it,
     * replies, and waits for the message named by `answer` when it is given. Skipped without an
     * invite. The invite is the whole link with its `#` fragment, which holds the admins' request
     * keys. `am instrument` splits arguments on spaces, so `room` and `answer` are single words.
     */
    @Test
    fun joinByLinkAndReply() {
        val arguments = InstrumentationRegistry.getArguments()
        val invite = arguments.getString("invite") ?: return
        val room = requireNotNull(arguments.getString("room")) { "room is required with invite" }
        require('#' in invite) { "the invite lost its fragment on the way to the test: $invite" }
        onboard("Android")
        compose.onNodeWithTag("join").performClick()
        compose.onNodeWithTag("invite-link").performTextInput(invite)
        compose.onNodeWithTag("ask-join").performClick()
        // A clickable row merges its texts into its own semantics.
        val row = hasTestTag("room") and hasText(room, substring = true)
        compose.waitUntil(60_000) { shows(row) }
        compose.waitUntil(20_000) { shows(hasText("earlier message", substring = true)) }
        compose.onAllNodes(row)[0].performClick()
        compose.onNodeWithTag("composer").performTextInput("Android read your history")
        compose.onNodeWithTag("send").performClick()
        compose.waitUntil(15_000) { shows(hasText("Android read your history")) }
        val answer = arguments.getString("answer") ?: return
        compose.waitUntil(90_000) { shows(hasText(answer, substring = true)) }
    }
}
