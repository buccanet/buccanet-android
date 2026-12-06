package chat.buccanet.android.ui.conversation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import chat.buccanet.android.Session
import chat.buccanet.android.ui.InviteDialog
import chat.buccanet.android.ui.NoticeHost
import chat.buccanet.android.ui.appearance.AppearanceDialog
import chat.buccanet.android.ui.displayName
import chat.buccanet.android.ui.joinCards
import chat.buccanet.android.ui.report.ReportSheet
import chat.buccanet.android.ui.report.ReportTarget
import chat.buccanet.android.ui.report.reportTarget
import chat.buccanet.android.ui.theme.Buccanet
import uniffi.buccanet_ffi.RoomInfo

/** The sheets and dialogs a conversation opens over itself. */
private enum class Overlay { MEMBERS, ADD_PEOPLE, APPEARANCE }

/**
 * One room: the header, the people asking to join, the conversation and the composer. The room
 * is marked read up to its newest message while it is on screen.
 */
@Composable
fun Conversation(session: Session, roomId: String, onBack: () -> Unit) {
    val state by session.state.collectAsState()
    val room = state.rooms.firstOrNull { it.roomId == roomId } ?: return
    val outbox = rememberOutbox(session, roomId)
    val invites = rememberInvites(session, roomId)
    var overlay by remember { mutableStateOf<Overlay?>(null) }
    var reporting by remember { mutableStateOf<ReportTarget?>(null) }
    LaunchedEffect(roomId) { session.refreshMessages(roomId) }
    LaunchedEffect(roomId, state.messages[roomId]?.lastOrNull()?.seq) { session.markRead(roomId) }
    val terminal = Buccanet.terminal
    val title = room.displayName(state.contacts) ?: "Untitled room"
    val mine = myDevices(room, state.myDeviceId)
    val actions = HeaderActions(
        onBack = onBack,
        onMembers = { overlay = Overlay.MEMBERS },
        onInvite = invites::start,
        onAddPeople = if (room.peer == null) ({ overlay = Overlay.ADD_PEOPLE }) else null,
        onAppearance = { overlay = Overlay.APPEARANCE },
    )
    // The composer is the bottom bar, so a notice shows above it and the keyboard lifts both.
    Scaffold(
        topBar = { ConversationHeader(room, title, memberNames(room, mine, terminal), actions) },
        bottomBar = {
            val prompt = if (terminal) prompt(state.myName, title) else title
            val insets = WindowInsets.navigationBars.union(WindowInsets.ime)
            Composer(outbox, invites, prompt, Modifier.windowInsetsPadding(insets))
        },
        snackbarHost = { NoticeHost(session) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        ConversationBody(
            Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize(),
            cards = {
                val cards = state.joinCards().filter { it.roomId == roomId }
                JoinRequestCards(session, cards, onMore = { overlay = Overlay.MEMBERS })
            },
            list = { top ->
                val extras = ListExtras(outbox.outgoing, onReport = { reporting = it.reportTarget(room.members) })
                MessageList(state, room, extras, Modifier.fillMaxSize(), top)
            },
        )
    }
    Overlays(session, room, title, overlay, onDismiss = { overlay = null })
    invites.link?.let { link -> InviteDialog(link, onDismiss = { invites.link = null }) }
    reporting?.let { target -> ReportSheet(session, target, onDismiss = { reporting = null }) }
}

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
private val CardFade = 22.dp

/** The Terminal prompt's `me@room`, each side kept short; the composer adds the `›`. */
private fun prompt(myName: String, roomTitle: String): String =
    "${handle(myName).take(12)}@${handle(roomTitle).take(14)}"
