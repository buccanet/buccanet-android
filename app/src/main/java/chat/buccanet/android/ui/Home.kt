package chat.buccanet.android.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.unit.dp
import chat.buccanet.android.Session
import chat.buccanet.android.ui.contacts.AddContactDialog
import chat.buccanet.android.ui.contacts.ContactsPane
import chat.buccanet.android.ui.devices.DevicesPane
import chat.buccanet.android.ui.devices.JoinAsDeviceDialog

enum class HomeTab(val label: String) { CHATS("Chats"), CONTACTS("Contacts"), DEVICES("Devices") }

/** What a link the app was opened with asks for. */
enum class LinkKind { CONTACT, DEVICE, ROOM }

fun linkKind(link: String): LinkKind? = when {
    "/contact#" in link -> LinkKind.CONTACT
    "/link/" in link -> LinkKind.DEVICE
    "/join/" in link -> LinkKind.ROOM
    else -> null
}

/** The rooms, the person's contacts and its devices, one tab each. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Home(session: Session, onOpen: (String) -> Unit) {
    val state by session.state.collectAsState()
    var tab by rememberSaveable { mutableStateOf(HomeTab.CHATS) }
    var dialog by remember { mutableStateOf<Pair<LinkKind, String>?>(null) }
    var creating by remember { mutableStateOf(false) }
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
            TopAppBar(
                title = { Text("Buccanet") },
                actions = {
                    if (tab == HomeTab.CHATS) {
                        TextButton(onClick = { dialog = LinkKind.ROOM to "" }, modifier = Modifier.testTag("join")) { Text("Join") }
                        TextButton(onClick = { creating = true }, modifier = Modifier.testTag("new-room")) { Text("New room") }
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            PrimaryTabRow(selectedTabIndex = tab.ordinal) {
                HomeTab.entries.forEach { entry ->
                    Tab(
                        selected = tab == entry, onClick = { tab = entry }, text = { Text(entry.label) },
                        modifier = Modifier.testTag("tab-${entry.name.lowercase()}"),
                    )
                }
            }
            state.notice?.let {
                Text(
                    it, Modifier.fillMaxWidth().clickable { session.dismissNotice() }.padding(12.dp).testTag("notice"),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            when (tab) {
                HomeTab.CHATS -> RoomsPane(session, onOpen, onDevices = { tab = HomeTab.DEVICES })
                HomeTab.CONTACTS -> ContactsPane(session, onOpen)
                HomeTab.DEVICES -> DevicesPane(session)
            }
        }
    }
    LinkDialog(session, dialog, onDismiss = { dialog = null })
    if (creating) NewRoomDialog(session, onDismiss = { creating = false }, onCreated = { creating = false; onOpen(it) })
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
