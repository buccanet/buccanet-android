package chat.buccanet.android

import android.util.Log
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.printToLog
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.rules.RuleChain
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.junit.Test

/**
 * A device the relay forgets, played by a host script (.tmp/cross/forgotten.sh) that wipes the
 * relay's devices and restarts it once the app has a device. Without the `forgotten` argument
 * each test returns at once.
 */
@RunWith(AndroidJUnit4::class)
class ForgottenUiTest {
    val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(notificationsAllowed()).around(compose).around(object : TestWatcher() {
        override fun failed(e: Throwable?, description: Description?) {
            runCatching { compose.onRoot(useUnmergedTree = true).printToLog("buccanet-test") }
        }
    })

    private val armed get() = InstrumentationRegistry.getArguments().getString("forgotten") != null

    private fun shows(matcher: SemanticsMatcher) = compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()

    private fun onboard(name: String) {
        compose.waitUntil(30_000) { shows(hasText("Start chatting")) }
        compose.onNodeWithTag("name").performTextInput(name)
        compose.onNodeWithTag("start").performClick()
        compose.waitUntil(30_000) { shows(hasText("New room")) }
    }

    /** Creates a device, then waits for the relay to forget it while the app runs. */
    @Test
    fun forgottenWhileRunning() {
        if (!armed) return
        onboard("Forgetful")
        Log.i("buccanet-test", "onboarded yes")
        compose.waitUntil(150_000) { shows(hasTestTag("onboarding-notice")) }
        compose.waitUntil(5_000) { shows(hasText("The relay no longer knows this device", substring = true)) }
        Log.i("buccanet-test", "notice shown")
    }

    /** After a restart the app still offers a new device, and the new device works. */
    @Test
    fun newDeviceAfterRestart() {
        if (!armed) return
        compose.waitUntil(30_000) { shows(hasText("Start chatting")) || shows(hasText("New room")) }
        check(!shows(hasText("New room"))) { "the forgotten device came back after a restart" }
        onboard("Fresh start")
        Log.i("buccanet-test", "new-device works")
    }
}
