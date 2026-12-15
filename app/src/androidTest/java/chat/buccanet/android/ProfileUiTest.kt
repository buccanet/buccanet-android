package chat.buccanet.android

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import chat.buccanet.android.ui.Face
import chat.buccanet.android.ui.conversation.AdminActions
import chat.buccanet.android.ui.conversation.AdminButtons
import chat.buccanet.android.ui.conversation.BubbleView
import chat.buccanet.android.ui.conversation.EverydayMessage
import chat.buccanet.android.ui.conversation.MessageRow
import chat.buccanet.android.ui.conversation.TextLook
import chat.buccanet.android.ui.roominfo.LeaveDialog
import chat.buccanet.android.ui.theme.BuccanetTheme
import chat.buccanet.android.ui.theme.Preset
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import uniffi.buccanet_ffi.DeviceKind
import uniffi.buccanet_ffi.MemberInfo

/**
 * A member's profile in a group, as WhatsApp offers it: a tap on an author's face or name opens the profile, an
 * admin makes a member admin after a confirmation, and the only admin who leaves names a new admin first.
 */
@RunWith(AndroidJUnit4::class)
class ProfileUiTest {
    @get:Rule
    val compose = createComposeRule()

    private fun member(id: String, own: Boolean, admin: Boolean) = MemberInfo(
        deviceId = id,
        name = id.replaceFirstChar(Char::uppercase),
        kind = DeviceKind.HUMAN,
        admin = admin,
        personId = "person-$id",
        photo = null,
        silenced = false,
        own = own,
        verified = false,
        invitable = false,
    )

    @Test
    fun aTapOnAnAuthorsFaceOrNameOpensTheirProfile() {
        val opened = mutableListOf<String>()
        val handlers = object : RecordingHandlers() {
            override fun onMention(deviceId: String) {
                opened += deviceId
            }
        }
        val message = testMessage("m", 3u, text = "Hello from Bob").copy(senderDeviceId = "bob", authorName = "Bob")
        compose.setContent {
            BuccanetTheme(Preset.EVERYDAY) {
                val look = TextLook(Color.Blue)
                val row = MessageRow(message, firstInRun = true, lastInRun = true, day = null)
                EverydayMessage(
                    row,
                    Face("Bob", DeviceKind.HUMAN, "bob"),
                    "10:00",
                    300.dp,
                    BubbleView(handlers, look, look),
                )
            }
        }
        compose.onNodeWithTag("author-avatar").performClick()
        compose.onNodeWithTag("author-name").performClick()
        compose.runOnIdle { assertEquals(listOf("bob", "bob"), opened) }
    }

    @Test
    fun anAdminMakesAMemberAdminAfterConfirming() {
        val roles = mutableListOf<Boolean>()
        compose.setContent {
            BuccanetTheme(Preset.EVERYDAY) {
                // The profile lays the buttons in a column; a bare root would stack them on each other.
                Column {
                    AdminButtons(
                        member("bob", own = false, admin = false),
                        AdminActions(onRole = { roles += it }, onRemove = {}),
                    )
                }
            }
        }
        compose.onNodeWithTag("profile-make-admin").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("member-confirm").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("member-confirm").performClick()
        compose.waitForIdle()
        compose.runOnIdle { assertEquals(listOf(true), roles) }
    }

    @Test
    fun theOnlyAdminNamesASuccessorBeforeLeaving() {
        val room = testRoom("crew").copy(
            admin = true,
            members = listOf(member("pia", own = true, admin = true), member("bob", own = false, admin = false)),
        )
        val left = mutableListOf<String?>()
        compose.setContent {
            BuccanetTheme(Preset.EVERYDAY) {
                LeaveDialog(room, "Crew", onLeave = { left += it?.deviceId }, onDismiss = {})
            }
        }
        compose.onAllNodesWithTag("leave-successor").onFirst().performClick()
        compose.onNodeWithTag("leave-successor-confirm").performClick()
        compose.runOnIdle { assertEquals(listOf<String?>("bob"), left) }
    }
}
