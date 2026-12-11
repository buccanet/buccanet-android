package chat.buccanet.android.ui.newgroup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.buccanet_ffi.RoomPolicy
import uniffi.buccanet_ffi.SettingsEdit

class GroupChoicesTest {
    private val policy = RoomPolicy(approval = true, maxMembers = 32u, agentBurst = 4u)

    @Test
    fun peopleKeepTheOrderTheyWereChosenInAndATapTakesOneBack() {
        val choices = GroupChoices().toggled("ada").toggled("bob").toggled("cara").toggled("ada")
        assertEquals(listOf("bob", "cara"), choices.people)
    }

    @Test
    fun goingBackKeepsEveryChoice() {
        val details = GroupChoices(step = GroupStep.DETAILS, people = listOf("bob"), title = "Board")
        val back = details.copy(step = details.previous!!)
        assertEquals(GroupStep.PEOPLE, back.step)
        assertEquals(details.copy(step = GroupStep.PEOPLE), back)
        assertNull(back.previous)
        assertNull(GroupChoices(step = GroupStep.SETTINGS).next)
    }

    @Test
    fun theDetailsNeedANameToGoOn() {
        assertFalse(GroupChoices(step = GroupStep.DETAILS, title = "  ").ready)
        assertTrue(GroupChoices(step = GroupStep.DETAILS, title = "Board").ready)
        assertTrue(GroupChoices(step = GroupStep.PEOPLE).ready)
    }

    @Test
    fun settingsLeftAsANewRoomHasThemStayOutOfTheDraft() {
        val draft = GroupChoices(title = " Board ", description = "  ").draft(policy, ByteArray(0))
        assertEquals("Board", draft.title)
        assertNull(draft.description)
        assertEquals(SettingsEdit(null, null, null), draft.settings)
    }

    @Test
    fun changedSettingsAndApprovalGoIntoTheDraft() {
        val choices = GroupChoices(title = "Board", approval = false, people = listOf("bob"))
            .withSettings(SettingsEdit(true, null, null))
            .withSettings(SettingsEdit(null, 86_400u, null))
            .withSettings(SettingsEdit(null, null, false))
        val draft = choices.draft(policy, byteArrayOf(1))
        assertEquals(SettingsEdit(true, 86_400u, false), draft.settings)
        assertFalse(draft.policy.approval)
        assertEquals(32u, draft.policy.maxMembers)
        assertEquals(listOf("bob"), draft.persons)
    }
}
