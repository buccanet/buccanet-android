package chat.buccanet.android.ui

import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.runtime.derivedStateOf
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.SessionState
import chat.buccanet.android.ui.appearance.AppearanceDialog
import chat.buccanet.android.ui.contacts.AddContactDialog
import chat.buccanet.android.ui.contacts.ContactsPane
import chat.buccanet.android.ui.devices.DevicesPane
import chat.buccanet.android.ui.devices.JoinAsDeviceDialog
import chat.buccanet.android.ui.theme.Buccanet
import chat.buccanet.android.ui.theme.presetCase
import chat.buccanet.android.ui.theme.Wordmark
import chat.buccanet.android.ui.rooms.RoomRoutes
import chat.buccanet.android.ui.voice.MiniPlayer
import chat.buccanet.android.ui.rooms.RoomsPane
import chat.buccanet.android.ui.rooms.SearchRoutes
import uniffi.buccanet_ffi.Contact

enum class HomeTab(@param:StringRes val label: Int, @param:DrawableRes val icon: Int) {
    CHATS(R.string.home_tab_chats, R.drawable.ic_chats),
    CONTACTS(R.string.home_tab_contacts, R.drawable.ic_contacts),
    DEVICES(R.string.home_tab_devices, R.drawable.ic_devices),
}

/** What a link the app was opened with asks for, and the tab that takes it. */
enum class LinkKind(val tab: HomeTab) { CONTACT(HomeTab.CONTACTS), DEVICE(HomeTab.DEVICES), ROOM(HomeTab.CHATS) }

fun linkKind(link: String): LinkKind? = when {
    "/contact#" in link -> LinkKind.CONTACT
    "/link/" in link -> LinkKind.DEVICE
    "/join/" in link -> LinkKind.ROOM
    else -> null
}

/** Where the room list leads: a room, the profile, and Add a friend. [rooms] is where the room list stands. */
class HomeRoutes(
    val onOpen: (String) -> Unit,
    val onProfile: () -> Unit,
    val onAddFriend: () -> Unit,
    val onStarred: () -> Unit,
    val onArchive: () -> Unit,
    val onNewGroup: () -> Unit,
    val onMessage: (String, String) -> Unit,
    val onContact: (Contact) -> Unit,
    val rooms: RoomListPosition,
)

/**
 * The rooms, the person's contacts and its devices, one destination each in the navigation bar.
 * [tab] lives with the screen that shows Home, so a screen opened over it returns to the same tab.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Home(session: Session, routes: HomeRoutes, tab: HomeTab, onTab: (HomeTab) -> Unit) {
    val state by session.state.collectAsState()
    var dialog by remember { mutableStateOf<Pair<LinkKind, String>?>(null) }
    var appearance by remember { mutableStateOf(false) }
    val short = LocalConfiguration.current.screenHeightDp < COMPACT_HEIGHT_DP
    val barScroll = if (short) TopAppBarDefaults.enterAlwaysScrollBehavior() else null
    TakeRequests(session, state, onTab = onTab, onLink = { dialog = it })
    Scaffold(
        modifier = barScroll?.let { Modifier.nestedScroll(it.nestedScrollConnection) } ?: Modifier,
        topBar = {
            val actions = HomeActions(
                onJoin = { dialog = LinkKind.ROOM to "" },
                onAppearance = { appearance = true },
                onProfile = routes.onProfile,
                onStarred = routes.onStarred,
                onNewRoom = routes.onNewGroup.takeIf { short },
            )
            HomeBar(HomeBarState(tab, state.ownFace(), connectionLine(session), barScroll), actions)
        },
        bottomBar = {
            Column {
                VoiceBar(session, state, routes.onMessage)
                HomeNavigation(tab, onSelect = onTab)
            }
        },
        floatingActionButton = {
            if (tab == HomeTab.CHATS && !short) NewRoomButton(routes.rooms, onClick = routes.onNewGroup)
        },
        snackbarHost = { NoticeHost(session) },
    ) { padding ->
        Box(Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize()) {
            HomePane(session, routes, tab, onTab)
        }
    }
    LinkDialog(session, dialog, onOpen = routes.onOpen, onDismiss = { dialog = null })
    if (appearance) AppearanceDialog(onDismiss = { appearance = false })
}

/** The chosen tab's pane. */
@Composable
private fun HomePane(session: Session, routes: HomeRoutes, tab: HomeTab, onTab: (HomeTab) -> Unit) {
    when (tab) {
        HomeTab.CHATS -> RoomsPane(session, routes.rooms, roomRoutes(routes, onDevices = { onTab(HomeTab.DEVICES) }))
        HomeTab.CONTACTS -> ContactsPane(session, routes.onOpen, routes.onAddFriend)
        HomeTab.DEVICES -> DevicesPane(session)
    }
}

/** The voice message playing, outside its room: a tap goes back to it. */
@Composable
fun VoiceBar(session: Session, state: SessionState, onOpen: (String, String) -> Unit, hereRoom: String? = null) {
    val playback by session.voice.playback.collectAsState()
    if (playback == null || playback?.roomId == hereRoom) return
    val untitled = stringResource(R.string.rooms_untitled)
    MiniPlayer(
        session.voice,
        title = { roomId -> state.rooms.firstOrNull { it.roomId == roomId }?.displayName() ?: untitled },
        onOpen = onOpen,
    )
}

private fun roomRoutes(routes: HomeRoutes, onDevices: () -> Unit) = RoomRoutes(
    onOpen = routes.onOpen,
    onDevices = onDevices,
    onArchive = routes.onArchive,
    search = SearchRoutes(onRoom = routes.onOpen, onContact = routes.onContact, onMessage = routes.onMessage),
)

/** Takes a link the app was opened with, and a notification's request for the Devices tab. */
@Composable
private fun TakeRequests(
    session: Session,
    state: SessionState,
    onTab: (HomeTab) -> Unit,
    onLink: (Pair<LinkKind, String>) -> Unit,
) {
    LaunchedEffect(state.openedLink) {
        val link = state.openedLink ?: return@LaunchedEffect
        session.linkTaken()
        val kind = linkKind(link) ?: return@LaunchedEffect
        onTab(kind.tab)
        onLink(kind to link)
    }
    LaunchedEffect(state.requestedDevices) {
        if (!state.requestedDevices) return@LaunchedEffect
        onTab(HomeTab.DEVICES)
        session.requestTaken()
    }
}

/** What the room list's top bar opens. [onNewRoom] is set when New room sits in the bar, on a short window. */
private class HomeActions(
    val onJoin: () -> Unit,
    val onAppearance: () -> Unit,
    val onProfile: () -> Unit,
    val onStarred: () -> Unit,
    val onNewRoom: (() -> Unit)?,
)

/**
 * What the top bar shows: the tab, the person's face, the line about the relay while it is down, and on a short
 * window the [scroll] that hides the bar while the list scrolls down.
 */
@OptIn(ExperimentalMaterial3Api::class)
private class HomeBarState(
    val tab: HomeTab,
    val own: Face,
    val connection: String?,
    val scroll: TopAppBarScrollBehavior?,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeBar(bar: HomeBarState, actions: HomeActions) {
    TopAppBar(
        title = { HomeTitle(bar.connection) },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            scrolledContainerColor = MaterialTheme.colorScheme.background,
        ),
        scrollBehavior = bar.scroll,
        actions = {
            val profile = stringResource(R.string.home_profile)
            if (bar.tab == HomeTab.CHATS) {
                TextButton(onClick = actions.onJoin, modifier = Modifier.testTag("join")) {
                    Text(stringResource(R.string.home_join))
                }
                actions.onNewRoom?.let { onNewRoom ->
                    IconButton(onClick = onNewRoom, modifier = Modifier.testTag("new-room")) {
                        Icon(painterResource(R.drawable.ic_edit), stringResource(R.string.home_new_room))
                    }
                }
            }
            HomeMenu(actions)
            IconButton(
                onClick = actions.onProfile,
                modifier = Modifier.testTag("profile").semantics { contentDescription = profile },
            ) { Avatar(bar.own, 32.dp) }
        },
    )
}

/** The wordmark, and under it the link to the relay while it is down. */
@Composable
private fun HomeTitle(connection: String?) {
    Column {
        Wordmark()
        if (connection != null) {
            Text(
                presetCase(connection),
                Modifier.testTag("connection"),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun HomeMenu(actions: HomeActions) {
    var menu by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { menu = true }, modifier = Modifier.testTag("home-menu")) {
            Icon(painterResource(R.drawable.ic_more), stringResource(R.string.home_more))
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.home_starred)) },
                onClick = {
                    menu = false
                    actions.onStarred()
                },
                modifier = Modifier.testTag("starred-messages"),
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.home_appearance)) },
                onClick = {
                    menu = false
                    actions.onAppearance()
                },
                modifier = Modifier.testTag("appearance"),
            )
        }
    }
}

@Composable
private fun HomeNavigation(tab: HomeTab, onSelect: (HomeTab) -> Unit) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        HomeTab.entries.forEach { entry ->
            NavigationBarItem(
                selected = tab == entry,
                onClick = { onSelect(entry) },
                icon = { Icon(painterResource(entry.icon), null) },
                label = { TabLabel(presetCase(stringResource(entry.label))) },
                modifier = Modifier.testTag("tab-${entry.name.lowercase()}"),
            )
        }
    }
}

/**
 * The rooms' floating action: a new room. It shows its words while the list is at its top and folds to its icon once
 * the list scrolls, so it covers less of the rooms. This overload clears the text's semantics, so the icon carries the
 * label TalkBack reads.
 */
@Composable
private fun NewRoomButton(rooms: RoomListPosition, onClick: () -> Unit) {
    val accents = Buccanet.accents
    val atTop by remember(rooms) { derivedStateOf { rooms.list.firstVisibleItemIndex == 0 } }
    ExtendedFloatingActionButton(
        text = { Text(stringResource(R.string.home_new_room)) },
        icon = { Icon(painterResource(R.drawable.ic_edit), stringResource(R.string.home_new_room)) },
        onClick = onClick,
        expanded = atTop,
        modifier = Modifier.testTag("new-room"),
        shape = if (Buccanet.terminal) MaterialTheme.shapes.small else MaterialTheme.shapes.large,
        containerColor = accents.action,
        contentColor = accents.onAction,
    )
}

/**
 * Material's compact height. A window this short, as a phone on its side, shows only a few rooms, so New room moves
 * from a floating button over them into the top bar.
 */
private const val COMPACT_HEIGHT_DP = 480

@Composable
private fun LinkDialog(
    session: Session,
    dialog: Pair<LinkKind, String>?,
    onOpen: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val (kind, link) = dialog ?: return
    when (kind) {
        LinkKind.ROOM -> JoinDialog(session, link, onOpen = { roomId ->
            onDismiss()
            onOpen(roomId)
        }, onDismiss)

        LinkKind.CONTACT -> AddContactDialog(session, link, onDismiss)

        LinkKind.DEVICE -> JoinAsDeviceDialog(session, link, onDismiss)
    }
}

/** A tab's label on one line: at the largest text sizes it shrinks to fit its tab rather than break a word. */
@Composable
private fun TabLabel(text: String) {
    val style = LocalTextStyle.current
    Text(
        text,
        maxLines = 1,
        autoSize = TextAutoSize.StepBased(
            minFontSize = MaterialTheme.typography.labelSmall.fontSize,
            maxFontSize = style.fontSize,
        ),
    )
}
