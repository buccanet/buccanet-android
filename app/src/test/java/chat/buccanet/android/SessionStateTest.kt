package chat.buccanet.android

import org.junit.Assert.assertEquals
import org.junit.Test
import uniffi.buccanet_ffi.DeviceKind
import uniffi.buccanet_ffi.JoinPending
import uniffi.buccanet_ffi.PendingJoin

/** The join requests follow the rooms this device holds, as a leave, a Delete chat or a removal changes them. */
class SessionStateTest {
    private fun request(roomId: String, code: String? = null) =
        PendingJoin(roomId, "request-$roomId", "device", "Bob", DeviceKind.HUMAN, code)

    private val devices = testRoom("devices").copy(devices = true)

    @Test
    fun aRoomNoLongerHeldTakesItsJoinRequestsAlong() {
        val before = SessionState(pending = listOf(request("kept"), request("left"), request("devices", code = "1234")))
        val after = before.withRooms(listOf(testRoom("kept"), devices), emptyList())
        assertEquals(listOf("kept", "devices"), after.pending.map { it.roomId })
    }

    @Test
    fun theDevicesRoomStaysOutOfTheListWhileItsRequestsStay() {
        val after =
            SessionState(pending = listOf(request("devices", code = "1234"))).withRooms(listOf(devices), emptyList())
        assertEquals(emptyList<String>(), after.rooms.map { it.roomId })
        assertEquals(listOf("devices"), after.pending.map { it.roomId })
    }

    @Test
    fun aJoinRequestStopsWaitingOnceItsRoomArrives() {
        val waiting = listOf(JoinPending("lantern", "mine", "Lantern deck"), JoinPending("crew", "other", null))
        val after = SessionState().withRooms(listOf(testRoom("lantern")), waiting)
        assertEquals(listOf("crew"), after.waitingJoins.map { it.roomId })
    }
}
