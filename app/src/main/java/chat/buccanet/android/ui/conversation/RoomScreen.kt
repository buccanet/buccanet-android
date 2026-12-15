package chat.buccanet.android.ui.conversation

import chat.buccanet.android.ui.theme.ActionButton
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.media.VoiceTake
import chat.buccanet.android.media.draft
import chat.buccanet.android.ui.InviteDialog
import chat.buccanet.android.ui.appearance.AppearanceDialog
import chat.buccanet.android.ui.attach.AttachFlow
import chat.buccanet.android.ui.attach.AttachRoutes
import chat.buccanet.android.ui.attach.AttachSheet
import chat.buccanet.android.ui.attach.ComposerRoutes
import chat.buccanet.android.ui.attach.MediaComposer
import chat.buccanet.android.ui.attach.rememberAttachFlow
import chat.buccanet.android.ui.gatherings.EventComposer
import chat.buccanet.android.ui.gatherings.PollComposer
import chat.buccanet.android.ui.report.ReportSheet
import chat.buccanet.android.ui.roominfo.InfoRoutes
import chat.buccanet.android.ui.roominfo.MemberSheet
import chat.buccanet.android.ui.roominfo.RoomInfoScreen
import chat.buccanet.android.ui.report.ReportTarget
import chat.buccanet.android.ui.theme.Spacing
import chat.buccanet.android.ui.voice.VoiceComposing
import chat.buccanet.android.ui.voice.TellRecording
import chat.buccanet.android.ui.voice.rememberVoiceComposing
import uniffi.buccanet_ffi.RoomInfo
import uniffi.buccanet_ffi.AttachmentKind
import androidx.compose.runtime.collectAsState
import chat.buccanet.android.ui.viewer.MediaViewer
import chat.buccanet.android.ui.viewer.ViewerItem
import chat.buccanet.android.ui.wallpaper.LocalWallpapers
import chat.buccanet.android.ui.wallpaper.WallpaperDialog

/** The sheets and screens a conversation opens over itself. */
enum class Overlay { MEMBERS, ADD_PEOPLE, APPEARANCE, SEARCH, POLL, EVENT, CONTACT, INFO, WALLPAPER }

/**
 * What one open room holds while it is on screen: the composer and what sits beside it, the message actions, and the
 * sheet open over it.
 */
@Stable
class RoomScreen(
    val composition: Composition,
    val invites: Invites,
    val attach: AttachFlow,
    val voice: VoiceComposing,
    val interaction: MessageInteraction,
    val undo: SnackbarHostState,
    reportingState: MutableState<ReportTarget?>,
) {
    var overlay by mutableStateOf<Overlay?>(null)

    /** The member whose sheet is open, from a mention or the room details. */
    var member by mutableStateOf<String?>(null)

    /** The person or message the report sheet is about, set by a message's Report. */
    var reporting by reportingState

    /** The height in pixels of the notices over the conversation's foot, which the newest messages rise above. */
    var noticeHeight by mutableIntStateOf(0)
}

@Composable
fun rememberRoomScreen(session: Session, room: RoomInfo): RoomScreen {
    val roomId = room.roomId
    val composition = rememberComposition(session, room)
    val invites = rememberInvites(session, roomId)
    val attach = rememberAttachFlow(session, roomId)
    val voice = rememberVoiceComposing(roomId, session.voiceDrafts)
    TellRecording(session, roomId, voice)
    val undo = remember { SnackbarHostState() }
    val reporting = remember { mutableStateOf<ReportTarget?>(null) }
    val interaction = rememberInteraction(session, room, composition, undo, onReport = { reporting.value = it })
    return remember(roomId) { RoomScreen(composition, invites, attach, voice, interaction, undo, reporting) }
}

/**
 * What the room's history answers on: the message actions, Back leaving a selection before the room, and the report
 * sheet a message's Report opens.
 */
@Composable
private fun rememberInteraction(
    session: Session,
    room: RoomInfo,
    composition: Composition,
    undo: SnackbarHostState,
    onReport: (ReportTarget) -> Unit,
): MessageInteraction {
    val effects = rememberEffects(session, undo, onReport)
    val current by rememberUpdatedState(room)
    val scope = rememberCoroutineScope()
    val interaction = remember(composition) { MessageInteraction(session, { current }, composition, scope, effects) }
    BackHandler(interaction.selecting) { interaction.clearSelection() }
    return interaction
}

/** The composer's sides: Attach opens the sheet, and a voice message goes with the reply the composer holds. */
fun RoomScreen.sides(session: Session, roomId: String) = ComposerSides(
    onAttach = { attach.choosing = true },
    voice = voice,
    onVoice = { take: VoiceTake ->
        val reply = composition.replyTo?.id
        composition.dropReply()
        session.launch { session.media.send(roomId, "", listOf(take.draft()), reply) }
    },
)

/** In place of the composer when only admins write: why the person cannot, while reactions and answers still work. */
@Composable
fun AdminsOnlyBar(modifier: Modifier) {
    Text(
        stringResource(R.string.room_admins_only_bar),
        modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer).padding(Spacing.L).testTag(
            "admins-only",
        ),
        textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * In place of the composer when the other person deleted the direct chat: messages here no longer reach them, and
 * New chat opens a fresh chat with them.
 */
@Composable
fun PeerLeftBar(session: Session, personId: String, name: String?, modifier: Modifier) {
    val who = name ?: stringResource(R.string.rooms_untitled)
    Column(
        modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer).padding(Spacing.L)
            .testTag("peer-left"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.S),
    ) {
        Text(
            stringResource(R.string.chat_peer_left, who),
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ActionButton(onClick = {
            session.launch {
                runCatching { session.people.openDirect(personId) }
                    .onSuccess { chat -> chat?.let { session.show(it.roomId) } }
                    .onFailure(session::fail)
            }
        }, modifier = Modifier.testTag("peer-left-new-chat")) { Text(stringResource(R.string.chat_new)) }
    }
}

/** The members sheet's ways out: closed, or to a member's profile in its place. */
private fun RoomScreen.memberRoutes() = MemberRoutes(onDismiss = { overlay = null }, onMember = { deviceId ->
    overlay = null
    member = deviceId
})

/** The sheets of the room: members, people to add, appearance, the attach flow, a poll or an event, the report. */
@Composable
fun RoomOverlays(session: Session, room: RoomInfo, title: String, screen: RoomScreen) {
    val close = { screen.overlay = null }
    when (screen.overlay) {
        Overlay.MEMBERS -> MembersSheet(session, room, title, screen.memberRoutes())

        Overlay.ADD_PEOPLE -> AddPeopleSheet(session, room, title, close)

        Overlay.APPEARANCE -> AppearanceDialog(close)

        Overlay.POLL -> PollComposer(onSend = { draft ->
            close()
            session.launch { session.gatherings.poll(room.roomId, draft) }
        }, onDismiss = close)

        Overlay.EVENT -> EventComposer(null, onSend = { info ->
            close()
            session.launch { session.gatherings.event(room.roomId, info) }
        }, onDismiss = close)

        Overlay.CONTACT -> ContactShareSheet(session, room.roomId, close)

        Overlay.WALLPAPER -> LocalWallpapers.current?.let { WallpaperDialog(it, room.roomId, close) }

        Overlay.INFO -> RoomInfoScreen(
            session,
            room,
            title,
            InfoRoutes(onBack = close, onMessage = { id ->
                close()
                session.launch { session.conversations.jumpTo(room.roomId, id) }
            }),
        )

        Overlay.SEARCH, null -> Unit
    }
    room.members.firstOrNull { it.deviceId == screen.member }?.let { member ->
        MemberSheet(session, room.roomId, member, onDismiss = { screen.member = null })
    }
    Viewer(session, screen.interaction)
    AttachOverlays(screen)
    screen.invites.link?.let { link -> InviteDialog(link, onDismiss = { screen.invites.link = null }) }
    screen.reporting?.let { target -> ReportSheet(session, target, onDismiss = { screen.reporting = null }) }
}

/** The full screen viewer over the room's photos and videos, opened on the one tapped. */
@Composable
private fun Viewer(session: Session, interaction: MessageInteraction) {
    val (message, attachment) = interaction.viewing ?: return
    val timeline by session.conversations.timeline.collectAsState()
    val items = timeline?.items.orEmpty().filterNot { it.deleted }.flatMap { m ->
        m.attachments.filter { it.kind == AttachmentKind.IMAGE || it.kind == AttachmentKind.VIDEO }.map {
            ViewerItem(m, it)
        }
    }
    val start = items.indexOfFirst { it.message.id == message.id && it.attachment.id == attachment.id }.coerceAtLeast(0)
    MediaViewer(
        items,
        start,
        picture = session.media::picture,
        thumbnail = session.media::thumbnail,
        file = session.media::file,
        onNotice = {},
        onClose = { interaction.viewing = null },
    )
}

@Composable
private fun AttachOverlays(screen: RoomScreen) {
    val attach = screen.attach
    if (attach.choosing) {
        val routes = AttachRoutes(
            onPicked = attach::picked,
            onPoll = { screen.overlay = Overlay.POLL },
            onEvent = { screen.overlay = Overlay.EVENT },
            onContact = { screen.overlay = Overlay.CONTACT },
        )
        AttachSheet(routes, onDismiss = { attach.choosing = false })
    }
    val picking = attach.picking ?: return
    val routes = ComposerRoutes(
        onAdd = { attach.choosing = true },
        onSend = {
            attach.send(screen.composition.replyTo?.id)
            screen.composition.dropReply()
        },
        onClose = attach::close,
    )
    MediaComposer(picking, attach.sending, routes)
}
