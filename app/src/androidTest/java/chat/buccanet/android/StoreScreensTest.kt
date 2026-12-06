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
 * three phases in turn and acts between them. Each screen goes to /data/local/tmp/buccanet-store under the name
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
        waitFor(By.res("copy-contact-link"), SHORT, "no Copy my link").click()
        report("CONTACT_LINK", awaitClipboard("/contact#"))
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
            device.waitForIdle(SETTLE)
            if (friend == friends.last()) capture("add-friend")
            device.pressBack()
        }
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
        waitFor(By.textContains(step), AGENT, "the agent's step never showed")
        device.waitForIdle(SETTLE)
        capture("conversation")
        waitFor(By.res("members"), SHORT, "no members button").click()
        waitFor(By.textContains(step), SHORT, "the members show no step")
        device.waitForIdle(SETTLE)
        capture("members")
        device.pressBack()
        waitFor(By.desc("Back to chats"), SHORT, "no way back to chats").click()
        waitFor(By.res("tab-chats"), SHORT, "no room list")
        device.waitForIdle(SETTLE)
        capture("rooms")
        waitFor(By.res("tab-contacts"), SHORT, "no Contacts tab").click()
        waitFor(By.res("contact"), SHORT, "no contact listed")
        device.waitForIdle(SETTLE)
        capture("contacts")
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

    /** The text the app copied, once it holds `part`; the app has the focus, so it may read its clipboard. */
    private fun awaitClipboard(part: String): String {
        var text = ""
        val copied = device.wait({
            instrumentation.runOnMainSync {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                text = clipboard.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
            }
            text.contains(part)
        }, SHORT)
        assertTrue("the app copied no $part link", copied == true)
        return text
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
        const val AGENT = 100_000L
        const val SHORT = 10_000L
        const val SETTLE = 2_000L
    }
}
