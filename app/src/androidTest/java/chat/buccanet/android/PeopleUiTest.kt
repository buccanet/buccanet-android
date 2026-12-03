package chat.buccanet.android

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToLog
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.junit.runner.RunWith

/**
 * Contacts, direct chats, invitations and devices, each driven by a host script that plays the
 * other side with bucca (.tmp/cross/phase3.sh). Each test reads its links from instrumentation
 * arguments and logs what the host needs under the tag `buccanet-test`; without its arguments
 * a test returns at once.
 */
@RunWith(AndroidJUnit4::class)
class PeopleUiTest {
    val compose = createAndroidComposeRule<MainActivity>()

    /** On failure the screen's semantics go to the log, while the activity still shows them. */
    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(notificationsAllowed()).around(compose).around(object : TestWatcher() {
        override fun failed(e: Throwable?, description: Description?) {
            runCatching { compose.onRoot(useUnmergedTree = true).printToLog("buccanet-test") }
        }
    })

    private val arguments get() = InstrumentationRegistry.getArguments()

    private fun shows(matcher: SemanticsMatcher) = compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()

    private fun report(key: String, value: String) = Log.i("buccanet-test", "$key $value")

    private fun textOf(tag: String): String =
        compose.onNodeWithTag(tag).fetchSemanticsNode().config.let { config ->
            config[androidx.compose.ui.semantics.SemanticsProperties.Text].joinToString("") { it.text }
        }

    private fun onboard(name: String) {
        compose.waitUntil(30_000) { shows(hasText("Start chatting")) || shows(hasTestTag("tab-chats")) }
        if (shows(hasText("Start chatting"))) {
            compose.onNodeWithTag("name").performTextInput(name)
            compose.onNodeWithTag("start").performClick()
        }
        compose.waitUntil(30_000) { shows(hasTestTag("tab-chats")) }
    }

    private fun clipboardText(): String {
        var text = ""
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val clipboard = compose.activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            text = clipboard.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
        }
        return text
    }

    private fun sendAndWait(text: String, answer: String?) {
        compose.waitUntil(30_000) { shows(hasTestTag("composer")) }
        compose.onNodeWithTag("composer").performTextInput(text)
        compose.onNodeWithTag("send").performClick()
        compose.waitUntil(20_000) { shows(hasText(text)) }
        if (answer != null) compose.waitUntil(120_000) { shows(hasText(answer, substring = true)) }
    }

    /** Copies this person's contact link from the Contacts tab and logs it as CONTACT_LINK. */
    @Test
    fun publishContactLink() {
        val name = arguments.getString("name") ?: return
        onboard(name)
        compose.onNodeWithTag("tab-contacts").performClick()
        compose.waitUntil(60_000) { shows(hasTestTag("copy-contact-link") and isEnabled()) }
        compose.onNodeWithTag("copy-contact-link").performClick()
        compose.waitUntil(20_000) { clipboardText().contains("/contact#") }
        report("CONTACT_LINK", clipboardText())
    }

    /**
     * Opens the `contact` link as https://app.buccanet.com would reach the app, adds the person,
     * messages them from the Contacts tab, and waits for their `answer` in the direct chat.
     */
    @Test
    fun contactAndDirect() {
        val link = arguments.getString("contact") ?: return
        val peer = requireNotNull(arguments.getString("peer"))
        onboard("Android")
        val opened = "https://app.buccanet.com/contact#" + link.substringAfter('#')
        compose.activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(opened)).setPackage(compose.activity.packageName))
        compose.waitUntil(20_000) { shows(hasTestTag("contact-link")) }
        compose.onNodeWithTag("add-contact").performClick()
        val row = hasTestTag("contact") and hasAnyDescendant(hasText(peer, substring = true))
        compose.waitUntil(20_000) { shows(row) }
        compose.onAllNodesWithTag("message-contact")[0].performClick()
        sendAndWait("Hello $peer from Android, in our direct chat", arguments.getString("answer"))
    }

    /** Waits for an invitation from `from`, who isn't a contact, accepts it, and chats in the room. */
    @Test
    fun acceptInvitation() {
        val from = arguments.getString("from") ?: return
        onboard("Android")
        val invitation = hasTestTag("invitation") and hasAnyDescendant(hasText(from, substring = true))
        compose.waitUntil(90_000) { shows(invitation) }
        compose.onAllNodesWithTag("accept-invitation")[0].performClick()
        val room = hasTestTag("room") and hasText(from, substring = true)
        compose.waitUntil(90_000) { shows(room) }
        compose.onAllNodes(room)[0].performClick()
        sendAndWait("Android accepted your invitation", arguments.getString("answer"))
    }

    /**
     * Makes a device link, logs it as DEVICE_LINK, waits for the device that opened it, logs the
     * code its card shows as WAITING_CODE, lets it in, and waits until the person lists it.
     */
    @Test
    fun linkDevice() {
        val expected = arguments.getString("device") ?: return
        onboard("Android")
        compose.onNodeWithTag("tab-devices").performClick()
        compose.onNodeWithTag("link-device").performClick()
        compose.waitUntil(30_000) { shows(hasTestTag("device-link")) }
        report("DEVICE_LINK", textOf("device-link"))
        compose.onNodeWithTag("copy-device-link").performClick()
        compose.waitUntil(120_000) { shows(hasTestTag("waiting-code")) }
        report("WAITING_CODE", textOf("waiting-code"))
        compose.onNodeWithTag("let-in-device").performClick()
        compose.waitUntil(90_000) { shows(hasTestTag("device") and hasAnyDescendant(hasText(expected, substring = true))) }
    }

    /**
     * On a fresh phone: joins the person of the `link` as a device, logs the code as DEVICE_CODE,
     * and waits until the other device let it in and the person's devices list `peer`.
     */
    @Test
    fun joinAsDevice() {
        val link = arguments.getString("link") ?: return
        val peer = requireNotNull(arguments.getString("peer"))
        onboard("Android phone")
        compose.onNodeWithTag("tab-devices").performClick()
        compose.onNodeWithTag("join-as-device").performClick()
        compose.onNodeWithTag("device-link-input").performTextInput(link)
        compose.onNodeWithTag("ask-device").performClick()
        compose.waitUntil(30_000) { shows(hasTestTag("device-code")) }
        report("DEVICE_CODE", textOf("device-code"))
        compose.waitUntil(120_000) { shows(hasText("now one of your devices", substring = true)) }
        compose.waitUntil(30_000) { shows(hasTestTag("device") and hasAnyDescendant(hasText(peer, substring = true))) }
        compose.onNodeWithTag("tab-contacts").performClick()
        arguments.getString("contact")?.let { contact -> compose.waitUntil(60_000) { shows(hasTestTag("contact") and hasAnyDescendant(hasText(contact, substring = true))) } }
    }
}
