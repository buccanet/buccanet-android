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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import chat.buccanet.android.ui.InviteDialog
import chat.buccanet.android.ui.NoticeHost
import chat.buccanet.android.ui.appearance.AppearanceDialog
import chat.buccanet.android.ui.displayName
import chat.buccanet.android.ui.joinCards
import chat.buccanet.android.ui.report.ReportSheet
import chat.buccanet.android.ui.report.ReportTarget
import chat.buccanet.android.ui.report.reportTarget
import chat.buccanet.android.ui.theme.Buccanet
import chat.buccanet.android.ui.theme.Spacing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import uniffi.buccanet_ffi.RoomInfo

/** The sheets and dialogs a conversation opens over itself. */
private enum class Overlay { MEMBERS, ADD_PEOPLE, APPEARANCE }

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
    val timeline by session.conversations.timeline.collectAsState()
    val composition = rememberComposition(session, roomId, room.draft)
    val invites = rememberInvites(session, roomId)
    var overlay by remember { mutableStateOf<Overlay?>(null) }
    var reporting by remember { mutableStateOf<ReportTarget?>(null) }
    OpenTimeline(session, roomId)
    LaunchedEffect(roomId, room.lastSeq) { session.markRead(roomId) }
    val title = room.displayName(state.contacts) ?: stringResource(R.string.conversation_untitled)
    val live = liveMembers(room, state.activity[roomId].orEmpty())
    val actions = headerActions(room, invites, onBack, onOverlay = { overlay = it })
    val scope = rememberCoroutineScope()
    val view = ConversationView(
        myName = state.myName,
        handlers = handlers(session, room, scope, onReport = { reporting = it }),
        onOlder = { session.conversations.loadOlder(roomId) },
    )
    // The composer is the bottom bar, so a notice shows above it and the keyboard lifts both.
    Scaffold(
        topBar = { ConversationHeader(room, title, headerLine(session, room, live), actions) },
        bottomBar = {
            val prompt = if (Buccanet.terminal) prompt(state.myName, title) else title
            val insets = WindowInsets.navigationBars.union(WindowInsets.ime)
            Composer(composition, invites, prompt, Modifier.windowInsetsPadding(insets))
        },
        snackbarHost = { NoticeHost(session) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        ConversationBody(
            Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize(),
            cards = { JoinCards(session, state, roomId, onMore = { overlay = Overlay.MEMBERS }) },
            list = { top ->
                val shown = timeline?.takeIf { it.roomId == roomId } ?: return@ConversationBody
                MessageList(shown, room, live.filter { it.working }, view.copy(top = top), Modifier.fillMaxSize())
            },
        )
    }
    Overlays(session, room, title, overlay, onDismiss = { overlay = null })
    invites.link?.let { link -> InviteDialog(link, onDismiss = { invites.link = null }) }
    reporting?.let { target -> ReportSheet(session, target, onDismiss = { reporting = null }) }
}

/** What the header's controls open; Add people stays out of a direct chat. */
private fun headerActions(room: RoomInfo, invites: Invites, onBack: () -> Unit, onOverlay: (Overlay) -> Unit) =
    HeaderActions(
        onBack = onBack,
        onMembers = { onOverlay(Overlay.MEMBERS) },
        onInvite = invites::start,
        onAddPeople = if (room.peer == null) ({ onOverlay(Overlay.ADD_PEOPLE) }) else null,
        onAppearance = { onOverlay(Overlay.APPEARANCE) },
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

@Composable
private fun JoinCards(session: Session, state: SessionState, roomId: String, onMore: () -> Unit) {
    val cards = state.joinCards().filter { it.roomId == roomId }
    JoinRequestCards(session, cards, onMore = onMore)
}

/** What a message's actions do in this room. */
private fun handlers(session: Session, room: RoomInfo, scope: CoroutineScope, onReport: (ReportTarget) -> Unit) =
    MessageHandlers(
        onReport = { onReport(it.reportTarget(room.members)) },
        onRetry = { scope.launch { session.conversations.retry(it) } },
        onDiscard = { scope.launch { session.conversations.discard(it) } },
        onCopied = { session.notify(R.string.conversation_copied) },
    )

@Composable
private fun Overlays(session: Session, room: RoomInfo, title: String, overlay: Overlay?, onDismiss: () -> Unit) {
    when (overlay) {
        Overlay.MEMBERS -> MembersSheet(session, room, title, onDismiss)
        Overlay.ADD_PEOPLE -> AddPeopleSheet(session, room, title, onDismiss)
        Overlay.APPEARANCE -> AppearanceDialog(onDismiss)
        null -> Unit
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
