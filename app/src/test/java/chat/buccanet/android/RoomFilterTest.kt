package chat.buccanet.android

import chat.buccanet.android.ui.rooms.RoomFilter
import chat.buccanet.android.ui.rooms.archive
import chat.buccanet.android.ui.rooms.filtered
import org.junit.Assert.assertEquals
import org.junit.Test

class RoomFilterTest {
    private val rooms = listOf(
        testRoom("group"),
        testRoom("direct").copy(peer = "p", unread = 2u),
        testRoom("reminder").copy(markedUnread = true, lists = listOf("work")),
        testRoom("old").copy(archived = true, unread = 5u, lists = listOf("work")),
    )

    private fun ids(filter: RoomFilter) = rooms.filtered(filter).map { it.roomId }

    @Test
    fun eachFilterKeepsItsRoomsAndLeavesTheArchiveOut() {
        assertEquals(listOf("group", "direct", "reminder"), ids(RoomFilter.All))
        assertEquals(listOf("direct", "reminder"), ids(RoomFilter.Unread))
        assertEquals(listOf("group", "reminder"), ids(RoomFilter.Groups))
        assertEquals(listOf("reminder"), ids(RoomFilter.InList("work")))
        assertEquals(listOf("old"), rooms.archive().map { it.roomId })
    }
}
