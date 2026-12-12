package chat.buccanet.android

import chat.buccanet.android.ui.gatherings.nextChoices
import chat.buccanet.android.ui.gatherings.pollProblem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import uniffi.buccanet_ffi.PollOption
import uniffi.buccanet_ffi.PollView

class PollTest {
    private fun poll(multiple: Boolean, mine: Set<Int>) = PollView(
        question = "Day?",
        options = listOf("Tue", "Wed", "Thu").mapIndexed { i, text ->
            PollOption(text, if (i in mine) 1u else 0u, i in mine, emptyList())
        },
        multiple = multiple,
        closed = false,
        voters = mine.size.toUInt(),
        closesAtMs = null,
    )

    @Test
    fun aSingleAnswerReplacesTheChoiceAndMultipleOnesToggle() {
        assertEquals(listOf(2), nextChoices(poll(false, setOf(0)), 2))
        assertEquals(emptyList<Int>(), nextChoices(poll(false, setOf(0)), 0))
        assertEquals(listOf(0, 2), nextChoices(poll(true, setOf(0)), 2))
        assertEquals(listOf(2), nextChoices(poll(true, setOf(0, 2)), 0))
    }

    @Test
    fun aPollNeedsAQuestionTwoOptionsAndNoRepeat() {
        assertEquals(R.string.poll_needs_question, pollProblem(" ", listOf("a", "b")))
        assertEquals(R.string.poll_needs_options, pollProblem("Q", listOf("a", " ")))
        assertEquals(R.string.poll_same_option, pollProblem("Q", listOf("Yes", "yes")))
        assertNull(pollProblem("Q", listOf("Yes", "No", "")))
    }
}
