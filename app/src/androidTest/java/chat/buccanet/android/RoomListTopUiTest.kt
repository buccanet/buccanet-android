package chat.buccanet.android

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import chat.buccanet.android.ui.KeepTopInView
import chat.buccanet.android.ui.RoomListPosition
import chat.buccanet.android.ui.rooms.ARCHIVE_ENTRY
import chat.buccanet.android.ui.rooms.INVITATIONS_HEADER
import chat.buccanet.android.ui.rooms.RoomRowsContent
import chat.buccanet.android.ui.rooms.RowsAbove
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import uniffi.buccanet_ffi.DeviceKind
import uniffi.buccanet_ffi.Invitation

/** A room row's height, so the forty rooms run past the screen as a real list does. */
private val RowHeight = 72.dp

/**
 * The room list laid out as the rooms pane lays it, keyed the same way: an invitation arriving above the archive's
 * entry shows to a person at the top of the list, and leaves a person further down where they were.
 */
@RunWith(AndroidJUnit4::class)
class RoomListTopUiTest {
    @get:Rule
    val compose = createComposeRule()

    private val rooms = (1..40).map { testRoom("room-$it") }
    private val invitation =
        Invitation("letter", "eve", "Eve Stone", DeviceKind.HUMAN, roomId = "dm", direct = true, title = null)

    private fun showList(position: RoomListPosition, invited: () -> Boolean) {
        compose.setContent {
            val invitations = if (invited()) listOf(invitation) else emptyList()
            val content = RoomRowsContent(RowsAbove(invitations = invitations), listOf(testRoom("old")), rooms)
            KeepTopInView(position, content.topKey)
            LazyColumn(Modifier.testTag("rooms"), state = position.list) {
                if (content.above.invitations.isNotEmpty()) item(key = INVITATIONS_HEADER) { Text("Invitations") }
                items(content.above.invitations, key = { it.letterId }) {
                    Text("Eve Stone invites you", Modifier.testTag("invitation"))
                }
                item(key = ARCHIVE_ENTRY) { Text("Archived") }
                items(content.rooms, key = { it.roomId }) { Text(it.roomId, Modifier.height(RowHeight)) }
            }
        }
    }

    @Test
    fun anInvitationArrivingAboveShowsAtTheTop() {
        val position = RoomListPosition()
        var invited by mutableStateOf(false)
        showList(position) { invited }
        compose.runOnIdle { invited = true }
        compose.onNodeWithTag("invitation").assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, position.list.firstVisibleItemIndex) }
    }

    @Test
    fun anInvitationArrivingAboveKeepsAListReadFurtherDown() {
        val position = RoomListPosition()
        var invited by mutableStateOf(false)
        showList(position) { invited }
        compose.onNodeWithTag("rooms").performScrollToIndex(20)
        compose.runOnIdle { invited = true }
        compose.runOnIdle {
            val first = position.list.layoutInfo.visibleItemsInfo.first().key
            assertTrue("the person still reads room-20, not $first", first == "room-20")
        }
    }
}
