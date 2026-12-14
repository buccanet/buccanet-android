package chat.buccanet.android.ui.conversation

import chat.buccanet.android.ui.displayName
import androidx.annotation.StringRes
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.ui.FaceStack
import chat.buccanet.android.ui.connectionLine
import chat.buccanet.android.ui.face
import chat.buccanet.android.ui.theme.Buccanet
import chat.buccanet.android.ui.theme.Spacing
import chat.buccanet.android.ui.theme.presetCase
import uniffi.buccanet_ffi.DeviceKind
import uniffi.buccanet_ffi.RoomInfo

/** The width kept free on each side of the title: the two actions on the right, mirrored on the left. */
private val SideSlot = 96.dp

/** What the header's controls open. [onAddPeople] is null in a direct chat, which stays between two people. */
class HeaderActions(
    /** A direct chat, which the header and its menu call a chat, with no member list and no invite. */
    val direct: Boolean,
    val onBack: () -> Unit,
    val onMembers: () -> Unit,
    val onInvite: () -> Unit,
    val onAddPeople: (() -> Unit)?,
    val onAppearance: () -> Unit,
    val onSearch: () -> Unit,
    val onInfo: () -> Unit,
    val onWallpaper: () -> Unit,
)

/** What opens a room's details: Contact info for a direct chat, Room info for any other room. */
@StringRes
fun infoLabel(direct: Boolean): Int = if (direct) R.string.contact_info else R.string.room_info

/** The line under the room name: the link to the relay while it is down, then who is typing, then the members. */
class HeaderLine(val text: String, val status: Boolean)

/**
 * The line under the room name. Typing shows here, so the messages never move for it. The link to the relay comes
 * first while it is down, since the person waits on it.
 */
@Composable
fun headerLine(session: Session, room: RoomInfo, live: List<LiveMember>, online: Boolean): HeaderLine {
    connectionLine(session)?.let { return HeaderLine(it, status = true) }
    live.firstOrNull { it.recording }?.let {
        return HeaderLine(presetCase(stringResource(R.string.conversation_recording, it.name)), status = true)
    }
    val typing = live.filterNot { it.working || it.recording }.map { it.name }
    val text = when (typing.size) {
        0 -> return if (online) {
            HeaderLine(presetCase(stringResource(R.string.conversation_online)), status = true)
        } else {
            HeaderLine(memberNames(room), status = false)
        }

        1 -> stringResource(R.string.conversation_typing_one, typing[0])

        2 -> stringResource(R.string.conversation_typing_two, typing[0], typing[1])

        else -> pluralStringResource(R.plurals.conversation_typing_many, typing.size, typing.size)
    }
    return HeaderLine(presetCase(text), status = true)
}

/**
 * The names under the room title: the other members once each, then you, or who a direct chat waits for or lost.
 * Terminal writes handles.
 */
@Composable
private fun memberNames(room: RoomInfo): String {
    val terminal = Buccanet.terminal
    val names = otherMembers(room).map { member ->
        if (!terminal) member.name else handle(member.name) + if (member.kind == DeviceKind.AGENT) " [ai]" else ""
    }
    if (names.isEmpty() && room.peer != null) {
        val name = room.displayName() ?: stringResource(R.string.rooms_untitled)
        val words = if (room.peerLeft) R.string.system_left_chat else R.string.chat_waiting
        return presetCase(stringResource(words, name))
    }
    if (names.isEmpty()) return presetCase(stringResource(R.string.conversation_only_you))
    return (names + presetCase(stringResource(R.string.conversation_you))).joinToString(", ")
}

/**
 * The room at a glance: back, a small stack of member faces above the centred room name and a
 * line of member names, then info and more. Terminal drops the faces for a members count.
 */
@Composable
fun ConversationHeader(room: RoomInfo, title: String, line: HeaderLine, actions: HeaderActions) {
    val terminal = Buccanet.terminal
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(Modifier.windowInsetsPadding(TopAppBarDefaults.windowInsets)) {
            Box(Modifier.fillMaxWidth().padding(horizontal = Spacing.XS, vertical = Spacing.S)) {
                IconButton(onClick = actions.onBack, modifier = Modifier.align(Alignment.TopStart)) {
                    Icon(painterResource(R.drawable.ic_back), stringResource(R.string.conversation_back))
                }
                RoomTitle(
                    room,
                    title,
                    line,
                    Modifier.align(Alignment.TopCenter).padding(horizontal = SideSlot)
                        .clickable(
                            role = Role.Button,
                            onClickLabel = stringResource(infoLabel(actions.direct)),
                            onClick = actions.onInfo,
                        )
                        .padding(horizontal = Spacing.XS, vertical = Spacing.XXS),
                )
                Row(Modifier.align(Alignment.TopEnd)) {
                    MembersButton(room, !terminal || actions.direct, actions.onMembers, actions.onInfo)
                    MoreMenu(actions)
                }
            }
            if (terminal) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

/** The member faces in Everyday, the room name, and the line of member names. */
@Composable
private fun RoomTitle(room: RoomInfo, title: String, line: HeaderLine, modifier: Modifier) {
    val terminal = Buccanet.terminal
    Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.XXS),
    ) {
        if (!terminal) FaceStack(room.members.distinctBy { it.personId ?: it.deviceId }.map { it.face() })
        TitleLine(room, title)
        val colors = MaterialTheme.colorScheme
        Text(
            line.text,
            Modifier.testTag("header-line"),
            style = MaterialTheme.typography.bodyMedium,
            color = if (line.status) colors.primary else colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

/** The room's name, with a timer beside it when its messages disappear. */
@Composable
private fun TitleLine(room: RoomInfo, title: String) {
    val terminal = Buccanet.terminal
    Row(
        Modifier.padding(top = Spacing.XS),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.XS),
    ) {
        if (room.disappearingSecs > 0u) {
            val words =
                stringResource(R.string.room_disappearing_mark, disappearingWords(room.disappearingSecs.toInt()))
            Icon(
                painterResource(R.drawable.ic_timer),
                words,
                Modifier.size(18.dp).testTag("header-timer"),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            title,
            Modifier.weight(1f, fill = false).semantics { heading() },
            style = if (terminal) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun MembersButton(room: RoomInfo, infoOnly: Boolean, onMembers: () -> Unit, onInfo: () -> Unit) {
    if (infoOnly) {
        IconButton(onClick = onInfo, modifier = Modifier.testTag("room-info-open")) {
            Icon(painterResource(R.drawable.ic_info), stringResource(infoLabel(room.peer != null)))
        }
        return
    }
    val count = room.members.distinctBy { it.personId ?: it.deviceId }.size
    IconButton(onClick = onMembers, modifier = Modifier.testTag("members")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val label = pluralStringResource(R.plurals.conversation_members_count, count, count)
            Icon(painterResource(R.drawable.ic_group), label, tint = MaterialTheme.colorScheme.primary)
            Text("$count", style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun MoreMenu(actions: HeaderActions) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, modifier = Modifier.testTag("conversation-menu")) {
            Icon(painterResource(R.drawable.ic_more), stringResource(R.string.conversation_more))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(if (actions.direct) R.string.chat_search else R.string.room_search)) },
                onClick = {
                    open = false
                    actions.onSearch()
                },
                modifier = Modifier.testTag("room-search-open"),
            )
            if (!actions.direct) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.conversation_members)) },
                    onClick = {
                        open = false
                        actions.onMembers()
                    },
                )
            }
            actions.onAddPeople?.let { onAddPeople ->
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.conversation_add_people)) },
                    onClick = {
                        open = false
                        onAddPeople()
                    },
                    modifier = Modifier.testTag("add-people"),
                )
            }
            if (!actions.direct) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.conversation_invite_people)) },
                    onClick = {
                        open = false
                        actions.onInvite()
                    },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.wallpaper_menu)) },
                onClick = {
                    open = false
                    actions.onWallpaper()
                },
                modifier = Modifier.testTag("wallpaper-open"),
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.conversation_appearance)) },
                onClick = {
                    open = false
                    actions.onAppearance()
                },
            )
        }
    }
}
