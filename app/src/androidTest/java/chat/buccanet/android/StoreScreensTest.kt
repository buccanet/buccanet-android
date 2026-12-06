package chat.buccanet.android

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The screens of the Google Play listing (store/render.mjs), taken from the storeScreens build on an emulator, against
 * a local relay where store/cast.mjs plays the other people and the agent through `bucca mcp`. The script runs the
 * phases in turn and acts between them. Each screen goes to /data/local/tmp/buccanet-store under the name
 * `shot` gives it in store/listing.json. A phase without its instrumentation arguments returns at once.
 */
@RunWith(AndroidJUnit4::class)
class StoreScreensTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)
    private val context = instrumentation.targetContext
    private val arguments get() = InstrumentationRegistry.getArguments()

    /** Creates the device under `name`, then logs its contact link as CONTACT_LINK for the script. */
    @Test
    fun onboard() {
        val name = arguments.getString("name") ?: return
        device.executeShellCommand("rm -rf $SHOTS")
        device.executeShellCommand("mkdir -p $SHOTS")
        launch()
        waitFor(By.res("name"), START, "no onboarding").text = name
        waitFor(By.res("start").enabled(true), SHORT, "Start chatting stays off").click()
        waitFor(By.res("tab-contacts"), RELAY, "the device was not created").click()
        val copy = waitFor(By.res("copy-contact-link"), SHORT, "no Copy my link")
        report("CONTACT_LINK", copiedLink("/contact#") { copy.click() })
        // The system's clipboard preview covers the tabs, and a tap on its share chip would open Quick Share.
        val previewGone = device.wait(Until.gone(By.res("com.android.systemui", "clipboard_ui")), RELAY)
        assertTrue("the clipboard preview stayed on screen", previewGone)
    }

    /** Adds each friend name of `friends`, separated by commas, and takes the screen of the last one added. */
    @Test
    fun addFriends() {
        val friends = arguments.getString("friends")?.split(",") ?: return
        launch()
        for (friend in friends) {
            waitFor(By.res("tab-contacts"), START, "no Contacts tab").click()
            waitFor(By.res("add-friend"), SHORT, "no Add a friend").click()
            waitFor(By.res("friend-input"), SHORT, "no friend name field").text = friend
            waitFor(By.res("claim-friend").enabled(true), SHORT, "Add stays off").click()
            waitFor(By.res("friend-added"), RELAY, "$friend was not added")
            settle()
            if (friend == friends.last()) capture("add-friend")
            device.pressBack()
        }
    }

    /**
     * Opens the app until each room of `joined`, separated by commas, shows, so the phone takes the invitations the
     * cast left and joins its rooms. The next phase starts the app again, whose stream then follows every room from the
     * start, the signals of agents included.
     */
    @Test
    fun joinRooms() {
        val rooms = arguments.getString("joined")?.split(",") ?: return
        launch()
        rooms.forEach { room -> waitFor(By.text(room), RELAY, "$room never showed") }
    }

    /**
     * Opens `room`, answers with `reply` and waits for the agent's `step`, then takes the conversation, its members,
     * the room list and the contacts.
     */
    @Test
    fun screens() {
        val room = arguments.getString("room") ?: return
        val reply = arguments.getString("reply").orEmpty()
        val step = arguments.getString("step").orEmpty()
        launch()
        waitFor(By.text(room), RELAY, "$room never showed").click()
        waitFor(By.res("composer"), SHORT, "no composer").text = reply
        waitFor(By.res("send"), SHORT, "no Send").click()
        val stepShown = device.wait(Until.hasObject(By.textContains(step)), AGENT)
        val live = device.findObject(By.res("live-line"))?.children?.joinToString { it.text.orEmpty() }
        assertTrue("the agent's step never showed; the live line says $live", stepShown)
        settle()
        capture("conversation")
        waitFor(By.res("members"), SHORT, "no members button").click()
        waitFor(By.textContains(step), SHORT, "the members show no step")
        settle()
        capture("members")
        device.pressBack()
        waitFor(By.desc("Back to chats"), SHORT, "no way back to chats").click()
        waitFor(By.res("tab-chats"), SHORT, "no room list")
        settle()
        capture("rooms")
        waitFor(By.res("tab-contacts"), SHORT, "no Contacts tab").click()
        waitFor(By.res("contact"), SHORT, "no contact listed")
        settle()
        capture("contacts")
    }

    /** Closes the notice a screen shows, such as a history shared on joining, and lets the screen come to rest. */
    private fun settle() {
        // A newer notice can replace the one closed, so a few are closed in turn.
        repeat(NOTICES) {
            val notice = device.findObject(By.res("notice")) ?: return@repeat
            notice.findObject(By.desc("Close"))?.click()
            device.wait(Until.gone(By.res("notice")), SHORT)
        }
        device.waitForIdle(SETTLE)
    }

    private fun launch() {
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        context.startActivity(intent!!.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
    }

    private fun waitFor(selector: BySelector, timeout: Long, failure: String): UiObject2 {
        val found = device.wait(Until.findObject(selector), timeout)
        if (found == null) capture("missing")
        assertNotNull(failure, found)
        return found
    }

    private fun clipboardText(): String {
        var text = ""
        instrumentation.runOnMainSync {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            text = clipboard.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
        }
        return text
    }

    /**
     * The link `copy` puts on the clipboard, once it holds `part`. The clipboard outlives the app's data, so a link
     * an earlier run copied counts only once the copy replaced it. The app has the focus, so it may read its clipboard.
     */
    private fun copiedLink(part: String, copy: () -> Unit): String {
        val before = clipboardText()
        copy()
        val copied = device.wait({ clipboardText().let { it != before && it.contains(part) } }, SHORT)
        assertTrue("the app copied no $part link", copied == true)
        return clipboardText()
    }

    private fun report(key: String, value: String) = Log.i(TAG, "$key $value")

    private fun capture(name: String) {
        device.executeShellCommand("screencap -p $SHOTS/$name.png")
    }

    private companion object {
        const val TAG = "buccanet-test"
        const val SHOTS = "/data/local/tmp/buccanet-store"
        const val START = 30_000L
        const val RELAY = 60_000L
        // An agent's step reaches the room at once and with each heartbeat, 45 to 75 seconds apart.
        const val AGENT = 150_000L
        const val SHORT = 10_000L
        const val SETTLE = 2_000L
        const val NOTICES = 4
    }
}
