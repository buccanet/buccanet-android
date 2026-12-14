package chat.buccanet.android

import chat.buccanet.android.ui.rooms.ARCHIVE_ENTRY
import chat.buccanet.android.ui.rooms.INVITATIONS_HEADER
import chat.buccanet.android.ui.rooms.JOIN_REQUESTS_HEADER
import chat.buccanet.android.ui.rooms.NO_ROOMS
import chat.buccanet.android.ui.rooms.RoomRowsContent
import chat.buccanet.android.ui.rooms.RowsAbove
import org.junit.Assert.assertEquals
import org.junit.Test
import uniffi.buccanet_ffi.DeviceKind
import uniffi.buccanet_ffi.Invitation
import uniffi.buccanet_ffi.JoinPending
import uniffi.buccanet_ffi.PendingJoin

/** The room list stays anchored to whichever row leads it, so a row arriving above the first room shows. */
class RoomRowsContentTest {
    private val rooms = listOf(testRoom("first"), testRoom("second"))
    private val archived = listOf(testRoom("old").copy(archived = true))
    private val invitation =
        Invitation("letter", "eve", "Eve Stone", DeviceKind.HUMAN, roomId = "dm", direct = true, title = null)

    private fun pending(id: String, code: String?) = PendingJoin("room", id, "device", "Bob", DeviceKind.HUMAN, code)

    private fun content(above: RowsAbove = RowsAbove()) = RoomRowsContent(above, archived, rooms)

    @Test
    fun theRowAboveTheRoomsLeadsTheList() {
        assertEquals(ARCHIVE_ENTRY, content().topKey)
        assertEquals(INVITATIONS_HEADER, content(RowsAbove(invitations = listOf(invitation))).topKey)
        assertEquals(JOIN_REQUESTS_HEADER, content(RowsAbove(joins = listOf(pending("join", null)))).topKey)
        val device = RowsAbove(waitingDevices = listOf(pending("device-request", "1234")))
        assertEquals("device-request", content(device).topKey)
        val joining = RowsAbove(joining = listOf(JoinPending("lantern", "mine", "Lantern deck")))
        assertEquals("joining-mine", content(joining).topKey)
    }

    @Test
    fun withNothingAboveTheFirstRoomLeadsAndAnEmptyListItsLine() {
        assertEquals("first", RoomRowsContent(RowsAbove(), emptyList(), rooms).topKey)
        assertEquals(NO_ROOMS, RoomRowsContent(RowsAbove(), emptyList(), emptyList()).topKey)
    }
}
