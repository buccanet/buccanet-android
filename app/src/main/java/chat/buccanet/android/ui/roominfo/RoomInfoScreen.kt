package chat.buccanet.android.ui.roominfo

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import chat.buccanet.android.ui.theme.states
import chat.buccanet.android.ui.theme.Buccanet
import chat.buccanet.android.ui.NoticeHost
import androidx.compose.foundation.layout.navigationBarsPadding
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.media.roomPhoto
import chat.buccanet.android.ui.Avatar
import chat.buccanet.android.ui.Face
import chat.buccanet.android.ui.conversation.RoomNotifications
import chat.buccanet.android.ui.face
import chat.buccanet.android.ui.theme.SectionTitle
import chat.buccanet.android.ui.theme.Spacing
import uniffi.buccanet_ffi.DeviceKind
import uniffi.buccanet_ffi.MemberInfo
import uniffi.buccanet_ffi.RoomInfo

/** Where the room details lead: back to the room, and to a message of it. */
class InfoRoutes(val onBack: () -> Unit, val onMessage: (String) -> Unit)

/**
 * A room's details, the most used first: its photo, title and description, its members with their admin label and
 * verified mark, what was shared in it, its starred messages, its notifications and lock, and for admins its settings.
 * A member's row opens that member's sheet.
 */
@Composable
fun RoomInfoScreen(session: Session, room: RoomInfo, title: String, routes: InfoRoutes) {
    // The member's device id, so the sheet follows the room's live state, such as a verification just made.
    var member by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<RoomText?>(null) }
    var leaving by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = routes.onBack, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            // The details cover the room, so its notices, such as a refused setting, show here.
            Box(Modifier.fillMaxSize()) {
                val actions =
                    InfoActions(
                        routes,
                        onEdit = { editing = it },
                        onMember = { member = it },
                        onLeave = { leaving = true },
                    )
                if (room.peer != null) {
                    ContactInfo(session, room, title, routes)
                } else {
                    InfoList(session, room, title, actions)
                }
                Box(Modifier.align(Alignment.BottomCenter).navigationBarsPadding()) { NoticeHost(session) }
            }
        }
    }
    room.members.firstOrNull { it.deviceId == member }?.let {
        MemberSheet(session, room.roomId, it, onDismiss = { member = null })
    }
    if (leaving) {
        LeaveDialog(
            room,
            title,
            onLeave = { successor ->
                leaving = false
                session.launch { session.gatherings.leave(room.roomId, successor) }
            },
            onDismiss = { leaving = false },
        )
    }
    editing?.let { kind -> TextEditor(session, room, title, kind, onDone = { editing = null }) }
}

/** The editor of the room's name or description, which saves through the core and closes. */
@Composable
private fun TextEditor(session: Session, room: RoomInfo, title: String, kind: RoomText, onDone: () -> Unit) {
    val current = if (kind == RoomText.NAME) title else room.description.orEmpty()
    RoomTextDialog(kind, current, onSave = { text ->
        onDone()
        session.launch {
            when (kind) {
                RoomText.NAME -> if (text != title) session.gatherings.rename(room.roomId, text)
                RoomText.DESCRIPTION -> session.gatherings.describe(room.roomId, text)
            }
        }
    }, onDismiss = onDone)
}

/** Where the details lead, and what their buttons and rows open: the name and description editors, a member, Leave. */
private class InfoActions(
    val routes: InfoRoutes,
    val onEdit: (RoomText) -> Unit,
    val onMember: (String) -> Unit,
    val onLeave: () -> Unit,
)

/** The details, the most used first. */
@Composable
private fun InfoList(session: Session, room: RoomInfo, title: String, actions: InfoActions) {
    val routes = actions.routes
    LazyColumn(Modifier.fillMaxSize().testTag("room-info")) {
        item(key = "top") { InfoTop(session, room, title, routes.onBack, onEdit = actions.onEdit) }
        members(room, onMember = { actions.onMember(it.deviceId) })
        item(key = "shared") { SharedSection(session, room.roomId, direct = false, onMessage = routes.onMessage) }
        item(key = "notifications") { RoomNotifications(session, room) }
        item(key = "settings") { RoomSettingsSection(session, room) }
        if (room.admin) item(key = "invite-links") { InviteLinksSection(session, room.roomId) }
        item(key = "leave") {
            TextButton(
                onClick = actions.onLeave,
                modifier = Modifier.padding(Spacing.L).testTag("room-leave"),
            ) {
                Text(stringResource(R.string.leave_room), color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun InfoTop(session: Session, room: RoomInfo, title: String, onBack: () -> Unit, onEdit: (RoomText) -> Unit) {
    val resolver = LocalContext.current.contentResolver
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) session.launch { roomPhoto(resolver, uri)?.let { session.gatherings.photo(room.roomId, it) } }
    }
    Column(
        Modifier.fillMaxWidth().padding(Spacing.L),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.S),
    ) {
        Row(Modifier.fillMaxWidth()) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("room-info-back")) {
                Icon(painterResource(R.drawable.ic_back), stringResource(R.string.conversation_back))
            }
        }
        RoomPhoto(
            session,
            room,
            title,
            Modifier.size(96.dp).clip(CircleShape)
                .clickable(enabled = room.admin, onClickLabel = stringResource(R.string.info_photo_change)) {
                    pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
        )
        Text(title, style = MaterialTheme.typography.headlineSmall)
        Text(
            pluralStringResource(R.plurals.members_count, room.members.size, room.members.size),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val description = room.description?.takeIf { it.isNotBlank() }
        description?.let {
            Text(it, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.testTag("room-description"))
        }
        if (room.admin) AdminEdits(hasDescription = description != null, onEdit)
    }
}

/** An admin's ways to change the room's words: its name, and its description. */
@Composable
private fun AdminEdits(hasDescription: Boolean, onEdit: (RoomText) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.S)) {
        TextButton(onClick = { onEdit(RoomText.NAME) }, modifier = Modifier.testTag("room-rename")) {
            Text(stringResource(R.string.info_rename))
        }
        TextButton(onClick = { onEdit(RoomText.DESCRIPTION) }, modifier = Modifier.testTag("room-description-edit")) {
            Text(stringResource(if (hasDescription) R.string.info_edit_description else R.string.info_add_description))
        }
    }
}

/** The room's photo when it has one, else the face made from its name. */
@Composable
private fun RoomPhoto(session: Session, room: RoomInfo, title: String, modifier: Modifier) {
    val bytes by produceState<ByteArray?>(null, room.photo) {
        value = room.photo?.let { session.gatherings.roomPhoto(room.roomId) }
    }
    val bitmap = remember(bytes) { bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) } }
    if (bitmap != null) {
        Image(
            bitmap.asImageBitmap(),
            stringResource(R.string.info_photo),
            modifier.testTag("room-photo"),
            contentScale = ContentScale.Crop,
        )
    } else {
        val label = stringResource(R.string.info_photo)
        Box(modifier.semantics { contentDescription = label }) {
            Avatar(Face(title, DeviceKind.HUMAN, room.roomId), 96.dp)
        }
    }
}

/** The members, one row each with the admin label and the verified mark; this person's own devices say so. */
private fun LazyListScope.members(room: RoomInfo, onMember: (MemberInfo) -> Unit) {
    item(key = "members-title") { SectionTitle(stringResource(R.string.info_members)) }
    items(room.members, key = { "member-${it.deviceId}" }) { member ->
        Row(
            Modifier.fillMaxWidth().clickable {
                onMember(member)
            }.padding(horizontal = Spacing.L, vertical = Spacing.S).testTag("info-member"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.M),
        ) {
            Avatar(member.face(), 40.dp)
            Text(
                if (member.own) stringResource(R.string.members_name_you, member.name) else member.name,
                Modifier.weight(1f),
            )
            if (member.verified) {
                Icon(
                    painterResource(R.drawable.ic_verified),
                    stringResource(R.string.safety_verified),
                    Modifier.size(18.dp),
                    tint = Buccanet.states.success,
                )
            }
            if (member.admin) {
                Text(
                    stringResource(R.string.members_status_admin),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}
