package chat.buccanet.android.ui.conversation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.ui.FaceStack
import chat.buccanet.android.ui.face
import chat.buccanet.android.ui.theme.Buccanet
import uniffi.buccanet_ffi.RoomInfo

/** The width kept free on each side of the title: the two actions on the right, mirrored on the left. */
private val SideSlot = 96.dp

/** What the header's controls open. [onAddPeople] is null in a direct chat, which stays between two people. */
class HeaderActions(
    val onBack: () -> Unit,
    val onMembers: () -> Unit,
    val onInvite: () -> Unit,
    val onAddPeople: (() -> Unit)?,
    val onAppearance: () -> Unit,
)

/**
 * The room at a glance: back, a small stack of member faces above the centred room name and a
 * line of member names, then info and more. Terminal drops the faces for a members count.
 */
@Composable
fun ConversationHeader(room: RoomInfo, title: String, names: String, actions: HeaderActions) {
    val terminal = Buccanet.terminal
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(Modifier.windowInsetsPadding(TopAppBarDefaults.windowInsets)) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp)) {
                IconButton(onClick = actions.onBack, modifier = Modifier.align(Alignment.TopStart)) {
                    Icon(painterResource(R.drawable.ic_back), "Back to chats")
                }
                RoomTitle(
                    room, title, names,
                    Modifier.align(Alignment.TopCenter).padding(horizontal = SideSlot)
                        .clickable(role = Role.Button, onClickLabel = "Show members", onClick = actions.onMembers)
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                )
                Row(Modifier.align(Alignment.TopEnd)) {
                    MembersButton(room, terminal, actions.onMembers)
                    MoreMenu(actions)
                }
            }
            if (terminal) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

/** The member faces in Everyday, the room name, and the line of member names. */
@Composable
private fun RoomTitle(room: RoomInfo, title: String, names: String, modifier: Modifier) {
    val terminal = Buccanet.terminal
    Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (!terminal) FaceStack(room.members.distinctBy { it.personId ?: it.deviceId }.map { it.face() })
        Text(
            title,
            Modifier.padding(top = 4.dp).semantics { heading() },
            style = if (terminal) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        Text(
            names,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun MembersButton(room: RoomInfo, terminal: Boolean, onMembers: () -> Unit) {
    if (!terminal) {
        IconButton(onClick = onMembers, modifier = Modifier.testTag("members")) {
            Icon(painterResource(R.drawable.ic_info), "Members and room details")
        }
        return
    }
    val count = room.members.distinctBy { it.personId ?: it.deviceId }.size
    IconButton(onClick = onMembers, modifier = Modifier.testTag("members")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_group), "$count members", tint = MaterialTheme.colorScheme.primary)
            Text("$count", style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun MoreMenu(actions: HeaderActions) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, modifier = Modifier.testTag("conversation-menu")) {
            Icon(painterResource(R.drawable.ic_more), "More options")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text("Members") }, onClick = { open = false; actions.onMembers() })
            actions.onAddPeople?.let { onAddPeople ->
                DropdownMenuItem(
                    text = { Text("Add people") },
                    onClick = { open = false; onAddPeople() },
                    modifier = Modifier.testTag("add-people"),
                )
            }
            DropdownMenuItem(text = { Text("Invite people") }, onClick = { open = false; actions.onInvite() })
            DropdownMenuItem(text = { Text("Appearance") }, onClick = { open = false; actions.onAppearance() })
        }
    }
}
