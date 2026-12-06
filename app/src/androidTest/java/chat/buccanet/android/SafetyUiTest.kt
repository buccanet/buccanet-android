package chat.buccanet.android

import android.util.Log
import android.view.KeyEvent
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.printToLog
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.junit.runner.RunWith

/**
 * Reporting and deleting this device, each played against `bucca` on the Mac, whose relay keeps the reports and the
 * devices the host script checks in MongoDB. Each test reads its arguments from the instrumentation and logs what the
 * host needs under the tag `buccanet-test`; without its arguments a test returns at once.
 */
@RunWith(AndroidJUnit4::class)
class SafetyUiTest {
    val compose = createAndroidComposeRule<MainActivity>()

    /** On failure the screen's semantics go to the log, while the activity still shows them. */
    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(notificationsAllowed()).around(compose).around(object : TestWatcher() {
        override fun failed(e: Throwable?, description: Description?) {
            // A sheet or a menu opens a window of its own, so every root goes to the log.
            runCatching { compose.onAllNodes(isRoot(), useUnmergedTree = true).printToLog("buccanet-test") }
        }
    })

    private val arguments get() = InstrumentationRegistry.getArguments()

    private val session get() = (compose.activity.application as BuccanetApplication).session

    private fun shows(matcher: SemanticsMatcher) = compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()

    private fun report(key: String, value: String) = Log.i("buccanet-test", "$key $value")

    private fun onboard(name: String) {
        compose.waitUntil(30_000) { shows(hasText("Start chatting")) || shows(hasTestTag("tab-chats")) }
        if (shows(hasText("Start chatting"))) {
            compose.onNodeWithTag("name").performTextInput(name)
            compose.onNodeWithTag("start").performClick()
        }
        compose.waitUntil(30_000) { shows(hasTestTag("tab-chats")) }
    }

    /** Picks a reason on the open report sheet, writes the details and sends, then waits for the notice. */
    private fun sendReport(reason: String, details: String, notice: String) {
        compose.waitUntil(10_000) { shows(hasTestTag("report-reason-$reason")) }
        compose.onNodeWithTag("report-reason-$reason").performScrollTo().performClick()
        compose.onNodeWithTag("report-details").performScrollTo().performTextInput(details)
        compose.onNodeWithTag("send-report").performScrollTo().performClick()
        compose.waitUntil(30_000) { shows(hasText(notice, substring = true)) }
    }

    /**
     * Adds `peer` from the contact link `contact`, logs this phone's contact link as CONTACT_LINK, then reports `peer`
     * from Contacts for spam with Also block turned off, so `peer` can still write.
     */
    @Test
    fun reportContact() {
        val link = arguments.getString("contact") ?: return
        val peer = arguments.getString("peer") ?: return
        onboard("Android")
        report("CONTACT_LINK", runBlocking { session.people.contactLink() })
        compose.onNodeWithTag("tab-contacts").performClick()
        compose.onNodeWithTag("add-friend").performClick()
        compose.waitUntil(30_000) { shows(hasTestTag("friend-input")) }
        compose.onNodeWithTag("friend-input").performScrollTo().performTextInput(link)
        compose.onNodeWithTag("claim-friend").performScrollTo().performClick()
        val added = hasTestTag("friend-added") and hasAnyDescendant(hasText(peer, substring = true))
        compose.waitUntil(60_000) { shows(added) }
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        compose.waitUntil(10_000) { shows(hasTestTag("contact-more")) }
        compose.onNodeWithTag("contact-more").performClick()
        compose.onNodeWithTag("contact-report").performClick()
        compose.waitUntil(10_000) { shows(hasTestTag("report-block")) }
        compose.onNodeWithTag("report-block").performScrollTo().performClick()
        compose.onNodeWithTag("report-block").assertIsOff()
        sendReport("spam", "Store review test from a contact", "Report sent. The Buccanet maintainers review it")
        assertFalse("the report blocked the contact", shows(hasText("is blocked", substring = true)))
    }

    /** Opens the direct chat from `peer`, long presses its message holding `text`, and reports it with Also block. */
    @Test
    fun reportMessage() {
        val peer = arguments.getString("peer") ?: return
        val text = arguments.getString("text") ?: return
        onboard("Android")
        // A room row merges its texts into one clickable node.
        val room = hasTestTag("room") and hasText(peer, substring = true)
        compose.waitUntil(90_000) { shows(room) }
        compose.onNode(room).performClick()
        val message = hasTestTag("message") and hasAnyDescendant(hasText(text, substring = true))
        compose.waitUntil(60_000) { shows(message) }
        // The notice of the shared history sits over the bottom of the newest message, so the press lands near its top.
        compose.onNode(message).performTouchInput { longClick(percentOffset(0.5f, 0.15f)) }
        compose.waitUntil(10_000) { shows(hasTestTag("message-report")) }
        compose.onNodeWithTag("message-report").performClick()
        sendReport("harassment", "Store review test from a message", "$peer is blocked.")
    }

    /** Logs this device's id as DEVICE_ID, deletes it from Profile, and waits for onboarding. */
    @Test
    fun deleteDevice() {
        val name = arguments.getString("name") ?: return
        onboard(name)
        report("DEVICE_ID", session.state.value.myDeviceId)
        compose.onNodeWithTag("profile").performClick()
        compose.waitUntil(10_000) { shows(hasTestTag("delete-device")) }
        compose.onNodeWithTag("delete-device").performScrollTo().performClick()
        compose.onNodeWithTag("confirm-delete-device").performClick()
        compose.waitUntil(60_000) { shows(hasTestTag("start")) }
    }
}
