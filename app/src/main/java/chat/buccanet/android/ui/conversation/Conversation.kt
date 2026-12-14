package chat.buccanet.android.ui.conversation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.SessionState
import chat.buccanet.android.ui.VoiceBar
import chat.buccanet.android.ui.NoticeHost
import chat.buccanet.android.ui.displayName
import chat.buccanet.android.ui.joinCards
import chat.buccanet.android.ui.lock.LockedRoom
import chat.buccanet.android.ui.wallpaper.LocalRoomLook
import chat.buccanet.android.ui.wallpaper.LocalWallpapers
import chat.buccanet.android.ui.wallpaper.RoomBackground
import chat.buccanet.android.ui.wallpaper.rememberRoomLook
import chat.buccanet.android.ui.lock.SecureWindow
import chat.buccanet.android.ui.theme.Buccanet
import chat.buccanet.android.ui.theme.Spacing
import uniffi.buccanet_ffi.RoomInfo

/**
 * One room: the header, the people asking to join, the conversation and the composer. The room opens on the history
 * this phone holds, and is marked read up to its newest message while it is on screen.
 */
@Composable
fun Conversation(session: Session, roomId: String, onBack: () -> Unit) {
    val state by session.state.collectAsState()
    val found = state.rooms.firstOrNull { it.roomId == roomId }
    LeaveWhenGone(present = found != null, onBack = onBack)
    val room = found ?: return
    val unlocked by session.organizer.unlocked.collectAsState()
    SecureWindow(room.locked)
    if (room.locked && roomId !in unlocked) {
        LockedRoom(onBack, onUnlocked = { session.organizer.unlocked(roomId) })
        return
    }
    val look = LocalWallpapers.current?.let { rememberRoomLook(it, roomId) }
    CompositionLocalProvider(
        LocalMediaFiles provides session.media,
        LocalVoicePlayer provides session.voice,
        LocalRoomLook provides look,
        LocalKnownPeople provides knownPeople(state, room),
        LocalDirectChat provides (room.peer != null),
    ) { OpenRoom(session, state, room, onBack) }
}

/** The room once it may show: its history, header, composer and the sheets they open. */
@Composable
private fun OpenRoom(session: Session, state: SessionState, room: RoomInfo, onBack: () -> Unit) {
    val roomId = room.roomId
    val timeline by session.conversations.timeline.collectAsState()
    val screen = rememberRoomScreen(session, room)
    OpenTimeline(session, roomId)
    TakeRequestedMessage(
        session,
        roomId,
        state.requestedMessage?.takeIf { it.roomId == roomId }?.messageId,
        timeline?.takeIf { it.roomId == roomId }?.loaded == true,
    )
    LaunchedEffect(roomId, room.lastSeq) { session.markRead(roomId) }
    QueueNextVoice(session, timeline)
    val title = room.displayName() ?: stringResource(R.string.conversation_untitled)
    val activity = state.activity[roomId].orEmpty()
    val live = liveMembers(room, activity)
    val actions = headerActions(room, screen.invites, onBack, onOverlay = { screen.overlay = it })
    val look = HeaderLook(title, actions, live, online = peerOnline(room, activity))
    val view = conversationView(session, room, state.myName, screen.interaction)
    // The composer is the bottom bar, so a notice shows above it and the keyboard lifts both.
    Scaffold(
        topBar = { RoomTop(session, room, look, screen) },
        bottomBar = {
            val prompt = if (Buccanet.terminal) prompt(state.myName, title) else title
            RoomBottom(session, room, screen, prompt)
        },
        snackbarHost = { Snackbars(session, screen) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        ConversationBody(
            Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize(),
            cards = { JoinCards(session, state, roomId, onMore = { screen.overlay = Overlay.MEMBERS }) },
            list = { top ->
                val shown = timeline?.takeIf { it.roomId == roomId } ?: return@ConversationBody
                val working = live.filter { it.working }
                val notices = with(LocalDensity.current) { screen.noticeHeight.toDp() }
                RoomBackground(LocalRoomLook.current, Modifier.fillMaxSize()) {
                    MessageList(shown, room, working, view.copy(top = top, bottom = notices), Modifier.fillMaxSize())
                }
            },
        )
    }
    MessageOverlays(session, screen.interaction, onMember = { screen.member = it })
    RoomOverlays(session, room, title, screen)
}

/** The search bar while searching, else the header and pins, or the selection's bar. */
@Composable
private fun RoomTop(session: Session, room: RoomInfo, look: HeaderLook, screen: RoomScreen) {
    if (screen.overlay == Overlay.SEARCH) {
        RoomSearchBar(session, room.roomId, direct = room.peer != null, onClose = { screen.overlay = null })
    } else {
        ConversationTop(session, room, look, screen.interaction)
    }
}

/** The composer, or why the person cannot write: the other person left the chat, or only admins write. */
@Composable
private fun RoomBottom(session: Session, room: RoomInfo, screen: RoomScreen, prompt: String) {
    val insets = Modifier.windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
    val peer = room.peer
    if (room.peerLeft && peer != null) {
        PeerLeftBar(session, peer, room.displayName(), insets)
        return
    }
    if (!room.mayWrite) {
        AdminsOnlyBar(insets)
        return
    }
    Composer(screen.composition, room, screen.sides(session, room.roomId), prompt, insets)
}

/** What the header shows: the room's title, what its controls open, and who is busy. */
private class HeaderLook(
    val title: String,
    val actions: HeaderActions,
    val live: List<LiveMember>,
    val online: Boolean = false,
)

/** The header and the pinned messages, or the bar of a selection while messages are selected. */
@Composable
private fun ConversationTop(session: Session, room: RoomInfo, look: HeaderLook, interaction: MessageInteraction) {
    if (interaction.selecting) {
        SelectionBar(interaction)
        return
    }
    Column {
        ConversationHeader(room, look.title, headerLine(session, room, look.live, look.online), look.actions)
        Pins(session, room)
        StrangerBanner(session, room)
        val state by session.state.collectAsState()
        VoiceBar(
            session,
            state,
            onOpen = { roomId, messageId -> session.show(roomId, messageId) },
            hereRoom = room.roomId,
        )
    }
}

/** Undo after a deletion, above the session's notices. */
@Composable
private fun Snackbars(session: Session, screen: RoomScreen) {
    Column(Modifier.onSizeChanged { screen.noticeHeight = it.height }) {
        SnackbarHost(screen.undo)
        NoticeHost(session)
    }
}

/** What the header's controls open; Add people stays out of a direct chat. */
private fun headerActions(room: RoomInfo, invites: Invites, onBack: () -> Unit, onOverlay: (Overlay) -> Unit) =
    HeaderActions(
        direct = room.peer != null,
        onBack = onBack,
        onMembers = { onOverlay(Overlay.MEMBERS) },
        onInvite = invites::start,
        onAddPeople = if (room.peer == null) ({ onOverlay(Overlay.ADD_PEOPLE) }) else null,
        onAppearance = { onOverlay(Overlay.APPEARANCE) },
        onWallpaper = { onOverlay(Overlay.WALLPAPER) },
        onSearch = { onOverlay(Overlay.SEARCH) },
        onInfo = { onOverlay(Overlay.INFO) },
    )

/** A room that leaves the list while it is open, as when an admin removes this device, returns to the chats. */
@Composable
private fun LeaveWhenGone(present: Boolean, onBack: () -> Unit) {
    var seen by remember { mutableStateOf(false) }
    if (present) seen = true
    LaunchedEffect(present) { if (!present && seen) onBack() }
}

/** Opens the room's history while the conversation is on screen, and lets it go after. */
@Composable
private fun OpenTimeline(session: Session, roomId: String) {
    DisposableEffect(roomId) {
        session.launch { session.conversations.open(roomId) }
        onDispose { session.conversations.close(roomId) }
    }
}

/** Brings the message a starred entry or a search result named into view, once the room's history is open. */
@Composable
private fun TakeRequestedMessage(session: Session, roomId: String, messageId: String?, loaded: Boolean) {
    LaunchedEffect(messageId, loaded) {
        if (messageId == null || !loaded) return@LaunchedEffect
        session.messageTaken()
        if (!session.conversations.jumpTo(roomId, messageId)) session.notify(R.string.message_quote_missing)
    }
}

@Composable
private fun JoinCards(session: Session, state: SessionState, roomId: String, onMore: () -> Unit) {
    val cards = state.joinCards().filter { it.roomId == roomId }
    JoinRequestCards(session, cards, onMore = onMore)
}

private fun conversationView(session: Session, room: RoomInfo, myName: String, interaction: MessageInteraction) =
    ConversationView(
        myName = myName,
        direct = room.peer != null,
        handlers = interaction,
        onOlder = { session.conversations.loadOlder(room.roomId) },
        onFocusShown = { session.conversations.focusShown(room.roomId) },
        onNewest = { session.conversations.backToNewest(room.roomId) },
        onMentionReached = { session.conversations.mentionReached(room.roomId) },
        onMention = { id -> session.launch { session.conversations.jumpTo(room.roomId, id) } },
    )

/** The pinned messages of the room under its header; a tap jumps to the one shown. */
@Composable
private fun Pins(session: Session, room: RoomInfo) {
    var shown by remember(room.roomId) { mutableIntStateOf(0) }
    PinnedBar(room.pinned, shown, onShown = { shown = it }) { quote ->
        session.launch {
            if (!session.conversations.jumpTo(room.roomId, quote.id)) session.notify(R.string.message_quote_missing)
        }
    }
}

/**
 * The conversation under the pinned join cards: the cards sit on an opaque band of the ground over
 * the top of the list, and the messages scroll under it through a short fade. [list] gets the
 * height of the band and the fade, which it keeps free above its oldest message so every message
 * can scroll into view.
 */
@Composable
private fun ConversationBody(modifier: Modifier, cards: @Composable () -> Unit, list: @Composable (top: Dp) -> Unit) {
    var cardsHeight by remember { mutableIntStateOf(0) }
    val cardsDp = with(LocalDensity.current) { cardsHeight.toDp() }
    val ground = MaterialTheme.colorScheme.background
    Box(modifier) {
        list(if (cardsHeight == 0) 0.dp else cardsDp + CardFade)
        Column(Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().background(ground).onSizeChanged { cardsHeight = it.height }) { cards() }
            if (cardsHeight > 0) {
                val fade = Brush.verticalGradient(listOf(ground, ground.copy(alpha = 0f)))
                Box(Modifier.fillMaxWidth().height(CardFade).background(fade))
            }
        }
    }
}

/** The fade under the join cards, where messages scrolling up dissolve into the ground. */
private val CardFade = Spacing.XL

/** The Terminal prompt's `me@room`, each side kept short; the composer adds the `›`. */
private fun prompt(myName: String, roomTitle: String): String =
    "${handle(myName).take(12)}@${handle(roomTitle).take(14)}"

/** The person ids a contact card need not offer to add: the person's contacts and the person themself. */
private fun knownPeople(state: SessionState, room: RoomInfo): Set<String> =
    state.contacts.filterNot { it.blocked }.map { it.personId }.toSet() +
        room.members.filter { it.own }.mapNotNull { it.personId }
