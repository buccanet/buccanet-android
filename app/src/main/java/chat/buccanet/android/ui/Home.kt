package chat.buccanet.android.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.ui.appearance.AppearanceDialog
import chat.buccanet.android.ui.contacts.AddContactDialog
import chat.buccanet.android.ui.contacts.ContactsPane
import chat.buccanet.android.ui.devices.DevicesPane
import chat.buccanet.android.ui.devices.JoinAsDeviceDialog
import chat.buccanet.android.ui.theme.Buccanet
import chat.buccanet.android.ui.theme.Wordmark

enum class HomeTab(val label: String, @param:DrawableRes val icon: Int) {
    CHATS("Chats", R.drawable.ic_chats),
    CONTACTS("Contacts", R.drawable.ic_contacts),
    DEVICES("Devices", R.drawable.ic_devices),
}

/** What a link the app was opened with asks for. */
enum class LinkKind { CONTACT, DEVICE, ROOM }

fun linkKind(link: String): LinkKind? = when {
    "/contact#" in link -> LinkKind.CONTACT
    "/link/" in link -> LinkKind.DEVICE
    "/join/" in link -> LinkKind.ROOM
    else -> null
}

/** The rooms, the person's contacts and its devices, one destination each in the navigation bar. */
@Composable
fun Home(session: Session, onOpen: (String) -> Unit, onProfile: () -> Unit) {
    val state by session.state.collectAsState()
    var tab by rememberSaveable { mutableStateOf(HomeTab.CHATS) }
    var dialog by remember { mutableStateOf<Pair<LinkKind, String>?>(null) }
    var creating by remember { mutableStateOf(false) }
    var appearance by remember { mutableStateOf(false) }
    LaunchedEffect(state.openedLink) {
        val link = state.openedLink ?: return@LaunchedEffect
        session.linkTaken()
        val kind = linkKind(link) ?: return@LaunchedEffect
        tab = when (kind) { LinkKind.CONTACT -> HomeTab.CONTACTS; LinkKind.DEVICE -> HomeTab.DEVICES; LinkKind.ROOM -> HomeTab.CHATS }
        dialog = kind to link
    }
    LaunchedEffect(state.requestedDevices) {
        if (!state.requestedDevices) return@LaunchedEffect
        tab = HomeTab.DEVICES
        session.requestTaken()
    }
    Scaffold(
        topBar = {
            val actions = HomeActions(onJoin = { dialog = LinkKind.ROOM to "" }, onAppearance = { appearance = true }, onProfile = onProfile)
            HomeBar(tab, state.ownFace(), actions)
        },
        bottomBar = { HomeNavigation(tab, onSelect = { tab = it }) },
        floatingActionButton = { if (tab == HomeTab.CHATS) NewRoomButton(onClick = { creating = true }) },
        snackbarHost = { NoticeHost(session) },
    ) { padding ->
        Box(Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize()) {
            when (tab) {
                HomeTab.CHATS -> RoomsPane(session, onOpen, onDevices = { tab = HomeTab.DEVICES })
                HomeTab.CONTACTS -> ContactsPane(session, onOpen)
                HomeTab.DEVICES -> DevicesPane(session)
            }
        }
    }
    LinkDialog(session, dialog, onDismiss = { dialog = null })
    if (creating) NewRoomDialog(session, onDismiss = { creating = false }, onCreated = { creating = false; onOpen(it) })
    if (appearance) AppearanceDialog(onDismiss = { appearance = false })
}

/** What the room list's top bar opens. */
private class HomeActions(val onJoin: () -> Unit, val onAppearance: () -> Unit, val onProfile: () -> Unit)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeBar(tab: HomeTab, own: Face, actions: HomeActions) {
    TopAppBar(
        title = { Wordmark() },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
        actions = {
            if (tab == HomeTab.CHATS) TextButton(onClick = actions.onJoin, modifier = Modifier.testTag("join")) { Text("Join") }
            HomeMenu(actions.onAppearance)
            IconButton(
                onClick = actions.onProfile,
                modifier = Modifier.testTag("profile").semantics { contentDescription = "Your profile" },
            ) { Avatar(own, 32.dp) }
        },
    )
}

@Composable
private fun HomeMenu(onAppearance: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { menu = true }, modifier = Modifier.testTag("home-menu")) {
            Icon(painterResource(R.drawable.ic_more), "More options")
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(
                text = { Text("Appearance") },
                onClick = { menu = false; onAppearance() },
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
                label = { Text(if (Buccanet.terminal) entry.label.lowercase() else entry.label) },
                modifier = Modifier.testTag("tab-${entry.name.lowercase()}"),
            )
        }
    }
}

/**
 * The one floating action of the chats: a new room. The content overload keeps "New room" in the
 * button's semantics, so TalkBack reads it. The text and icon overload clears the text's semantics
 * and expects a label on the icon.
 */
@Composable
private fun NewRoomButton(onClick: () -> Unit) {
    val accents = Buccanet.accents
    ExtendedFloatingActionButton(
        onClick = onClick,
        modifier = Modifier.testTag("new-room"),
        shape = if (Buccanet.terminal) MaterialTheme.shapes.small else MaterialTheme.shapes.large,
        containerColor = accents.action,
        contentColor = accents.onAction,
    ) {
        Icon(painterResource(R.drawable.ic_edit), null)
        Spacer(Modifier.width(12.dp))
        Text("New room")
    }
}

@Composable
private fun LinkDialog(session: Session, dialog: Pair<LinkKind, String>?, onDismiss: () -> Unit) {
    val (kind, link) = dialog ?: return
    when (kind) {
        LinkKind.ROOM -> JoinDialog(session, link, onDismiss)
        LinkKind.CONTACT -> AddContactDialog(session, link, onDismiss)
        LinkKind.DEVICE -> JoinAsDeviceDialog(session, link, onDismiss)
    }
}
