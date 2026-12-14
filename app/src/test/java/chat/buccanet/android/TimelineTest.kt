package chat.buccanet.android

import org.junit.Assert.assertEquals
import org.junit.Test
import uniffi.buccanet_ffi.ChatMessage
import uniffi.buccanet_ffi.Delivery
import uniffi.buccanet_ffi.MessagePage

class TimelineTest {
    private fun message(id: String, seq: ULong, own: Boolean = false, delivery: Delivery? = null) =
        chatMessage(id, seq, own, delivery)

    private fun Timeline.ids() = items.map { it.id }

    @Test
    fun aQueuedTextKeepsItsPlaceAndIdUntilTheRelayTakesIt() {
        val sent = Timeline("r").withPage(MessagePage(listOf(message("a", 1u)), moreBefore = false))
            .took(message("mine", 0u, own = true, delivery = Delivery.PENDING))
            .took(message("b", 2u))
        assertEquals(listOf("a", "b", "mine"), sent.ids())
        val taken = sent.took(message("mine", 3u, own = true, delivery = Delivery.SENT))
        assertEquals(listOf("a", "b", "mine"), taken.ids())
        assertEquals(Delivery.SENT, taken.items.last().delivery)
        assertEquals(emptyList<ChatMessage>(), taken.outbox)
    }

    @Test
    fun rapidSendsKeepTheOrderTheyWereWrittenIn() {
        val sends = listOf("one", "two", "three")
        val timeline = sends.fold(Timeline("r")) { t, id -> t.took(message(id, 0u, own = true)) }
        assertEquals(listOf("one", "two", "three"), timeline.ids())
    }

    @Test
    fun aLatePendingCopyNeverReplacesTheStoredText() {
        val stored = Timeline("r").took(message("mine", 4u, own = true, delivery = Delivery.SENT))
        val late = stored.took(message("mine", 0u, own = true, delivery = Delivery.PENDING))
        assertEquals(listOf("mine"), late.ids())
        assertEquals(4uL, late.items.single().seq)
    }

    @Test
    fun ticksMoveForwardOnly() {
        val read = Timeline("r").took(message("mine", 2u, own = true, delivery = Delivery.SENT)).delivered(2u, 2u)
        assertEquals(Delivery.READ, read.items.single().delivery)
        val older = read.delivered(2u, 0u).took(message("mine", 2u, own = true, delivery = Delivery.DELIVERED))
        assertEquals(Delivery.READ, older.items.single().delivery)
    }

    @Test
    fun anOlderPageJoinsAtTheTopWithoutDuplicates() {
        val newest = Timeline("r").withPage(MessagePage(listOf(message("c", 3u), message("d", 4u)), moreBefore = true))
        val older = listOf(message("a", 1u), message("b", 2u), message("c", 3u))
        val both = newest.withPage(MessagePage(older, moreBefore = false))
        assertEquals(listOf("a", "b", "c", "d"), both.ids())
        assertEquals(false, both.moreBefore)
    }

    @Test
    fun aRetriedTextReplacesItsFailedEntry() {
        val failed = Timeline("r").took(message("mine", 0u, own = true, delivery = Delivery.FAILED))
        val retried = failed.took(message("mine", 0u, own = true, delivery = Delivery.PENDING))
        assertEquals(Delivery.PENDING, retried.outbox.single().delivery)
        assertEquals(emptyList<ChatMessage>(), retried.discarded("mine").items)
    }

    @Test
    fun aChangedMessageKeepsItsPlaceAndItsTicks() {
        val read = Timeline("r").took(message("a", 1u, own = true, delivery = Delivery.READ)).took(message("b", 2u))
        val edited = message("a", 1u, own = true, delivery = Delivery.SENT).copy(text = "new", editedAt = "now")
        val changed = read.changed(edited)
        assertEquals(listOf("a", "b"), changed.ids())
        assertEquals("new", changed.items.first().text)
        assertEquals(Delivery.READ, changed.items.first().delivery)
    }

    @Test
    fun removedMessagesLeaveWhereverTheySit() {
        val timeline = Timeline("r").took(message("a", 1u)).took(message("b", 2u)).took(message("q", 0u, own = true))
        assertEquals(listOf("b"), timeline.removed(listOf("a", "q")).ids())
    }

    @Test
    fun aJumpHoldsTheWindowAndLetsNewMessagesWait() {
        val newest =
            Timeline("r").withPage(MessagePage(listOf(message("y", 90u), message("z", 91u)), moreBefore = true))
        val window = newest.window(MessagePage(listOf(message("f", 10u), message("g", 11u)), moreBefore = true), "g")
        assertEquals(listOf("f", "g"), window.ids())
        assertEquals("g", window.focus)
        assertEquals(listOf("f", "g"), window.took(message("new", 92u)).ids())
        assertEquals("edited", window.changed(message("g", 11u).copy(text = "edited")).items.last().text)
    }

    @Test
    fun aQuoteFollowsTheDeletionOfItsMessage() {
        val quote =
            uniffi.buccanet_ffi.Quote(
                "a",
                "Ada",
                "hello",
                available = true,
                deleted = false,
                own = false,
                origin = null,
            )
        val reply = message("b", 2u, own = true).copy(replyTo = quote)
        val timeline = Timeline("r").took(message("a", 1u)).took(reply)
        val gone = timeline.changed(message("a", 1u).copy(deleted = true, text = ""))
        assertEquals(true, gone.items.last().replyTo?.deleted)
    }

    @Test
    fun twoLinesOfOneCommitShareASeqAndBothStay() {
        val page = MessagePage(listOf(message("described", 22u), message("disappearing", 22u)), moreBefore = false)
        val timeline = Timeline("r").withPage(page).took(message("later", 23u))
        assertEquals(listOf("described", "disappearing", "later"), timeline.ids())
    }
}
