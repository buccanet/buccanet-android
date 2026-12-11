package chat.buccanet.android.ui.conversation

import org.junit.Assert.assertEquals
import org.junit.Test

class LiveLinesTest {
    @Test
    fun aTerminalStepKeepsAcronymsAndDropsItsOwnEllipsis() {
        assertEquals("fixing the iOS build", terminalStep("Fixing the iOS build..."))
        assertEquals("README updates", terminalStep("README updates…"))
        assertEquals("x", terminalStep(" X "))
    }

    @Test
    fun theInviteNoticeNamesEveryoneInvited() {
        val joined = { first: String, last: String -> "$first and $last" }
        assertEquals("Gil", listedNames(listOf("Gil"), joined))
        assertEquals("Gil, Ada and Noa", listedNames(listOf("Gil", "Ada", "Noa"), joined))
    }
}
