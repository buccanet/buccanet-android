package chat.buccanet.android.ui.conversation

import org.junit.Assert.assertEquals
import org.junit.Test
import uniffi.buccanet_ffi.DeviceKind

class LiveLinesTest {
    private fun agent(step: String?) = LiveMember("d", "Claude", DeviceKind.AGENT, null, working = true, step = step)

    @Test
    fun anAgentThatNamesItsStepShowsIt() {
        assertEquals("Claude · Drafting release notes", agent("Drafting release notes").status())
        assertEquals("drafting release notes", agent("Drafting release notes").command())
        assertEquals("Claude is working on it", agent(null).status())
        assertEquals("working on it", agent(null).command())
        assertEquals("typing", LiveMember("d", "Ada", DeviceKind.HUMAN, null, working = false).command())
    }

    @Test
    fun aTerminalStepKeepsAcronymsAndDropsItsOwnEllipsis() {
        assertEquals("fixing the iOS build", terminalStep("Fixing the iOS build..."))
        assertEquals("README updates", terminalStep("README updates…"))
        assertEquals("x", terminalStep(" X "))
    }

    @Test
    fun theInviteNoticeNamesEveryoneInvited() {
        assertEquals("Invitation sent to Gil. The room lists them once they join.", invitedNotice(listOf("Gil")))
        assertEquals(
            "Invitations sent to Gil, Ada and Noa. The room lists them once they join.",
            invitedNotice(listOf("Gil", "Ada", "Noa")),
        )
    }
}
