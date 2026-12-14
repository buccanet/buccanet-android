package chat.buccanet.android

import chat.buccanet.android.ui.roominfo.leavingCloses
import org.junit.Assert.assertEquals
import org.junit.Test
import uniffi.buccanet_ffi.DeviceKind
import uniffi.buccanet_ffi.MemberInfo

/** Leaving closes a group the device is alone in, as the core does; a direct chat or a shared group is only left. */
class LeavingTest {
    private fun member(id: String) = MemberInfo(
        deviceId = id,
        name = id,
        kind = DeviceKind.HUMAN,
        admin = false,
        personId = null,
        photo = null,
        silenced = false,
        own = id == "pia",
        verified = false,
        invitable = false,
    )

    @Test
    fun onlyAGroupWithThisDeviceAloneCloses() {
        val alone = testRoom("alone").copy(members = listOf(member("pia")))
        val shared = testRoom("shared").copy(members = listOf(member("pia"), member("bob")))
        val waiting = testRoom("chat").copy(members = listOf(member("pia")), peer = "bob")
        assertEquals(listOf(true, false, false), listOf(alone, shared, waiting).map { it.leavingCloses() })
    }
}
