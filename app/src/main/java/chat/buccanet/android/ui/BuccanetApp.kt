package chat.buccanet.android.ui

import chat.buccanet.android.ui.conversation.LocalOwnDevice
import chat.buccanet.android.SessionState
import androidx.compose.ui.unit.dp
import androidx.compose.material3.VerticalDivider
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.core.content.ContextCompat
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.Status
import chat.buccanet.android.ui.conversation.Conversation
import chat.buccanet.android.ui.friends.AddFriendScreen
import chat.buccanet.android.ui.profile.ProfileRoutes
import chat.buccanet.android.ui.profile.ProfileScreen
import chat.buccanet.android.ui.newgroup.NewGroupScreen
import chat.buccanet.android.ui.notifications.NotificationsScreen
import chat.buccanet.android.ui.privacy.PrivacyScreen
import chat.buccanet.android.ui.starred.StarredScreen
import chat.buccanet.android.ui.wallpaper.LocalWallpapers
import chat.buccanet.android.ui.wallpaper.WallpaperStore
import chat.buccanet.android.ui.rooms.ArchivedScreen
import chat.buccanet.android.ui.theme.ActionButton
import chat.buccanet.android.ui.theme.AppearanceStore
import chat.buccanet.android.ui.theme.BuccanetTheme
import chat.buccanet.android.ui.theme.LocalAppearance
import chat.buccanet.android.ui.theme.Spacing
import chat.buccanet.android.ui.theme.Wordmark

@Composable
fun BuccanetApp(session: Session, appearance: AppearanceStore, wallpapers: WallpaperStore) {
    val state by session.state.collectAsState()
    val preset by appearance.preset.collectAsState()
    CompositionLocalProvider(
        LocalAppearance provides appearance,
        LocalPhotos provides session.photos,
        LocalWallpapers provides wallpapers,
        LocalOwnDevice provides state.myDeviceId,
    ) {
        BuccanetTheme(preset) {
            // The test tags double as resource ids, which UI Automator finds the controls by (StoreScreensTest).
            Surface(
                modifier = Modifier.fillMaxSize().semantics { testTagsAsResourceId = true },
                color = MaterialTheme.colorScheme.background,
            ) {
                when (state.status) {
                    Status.LOADING -> Loading()

                    Status.NEEDS_DEVICE -> Onboarding(session, state.notice)

                    Status.FAILED -> Failed(state.notice, onRetry = { session.retry() })

                    Status.READY -> {
                        AskForNotifications()
                        Chats(session)
                    }
                }
            }
        }
    }
}

@Composable
private fun Loading() {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding(),
        verticalArrangement = Arrangement.spacedBy(Spacing.XL, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Wordmark()
        CircularProgressIndicator()
    }
}

/** The device could not start, often because the relay was out of reach; Try again starts it once more. */
@Composable
private fun Failed(reason: String?, onRetry: () -> Unit) {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(Spacing.XXL),
        verticalArrangement = Arrangement.spacedBy(Spacing.L, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Wordmark()
        Text(
            stringResource(R.string.app_failed_title),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        reason?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center) }
        ActionButton(onClick = onRetry, modifier = Modifier.testTag("retry")) {
            Text(stringResource(R.string.app_try_again))
        }
    }
}

/** Android 13 and later ask once, after the device is ready, before the app may notify. */
@Composable
private fun AskForNotifications() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    var asked by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { asked = true }
    LaunchedEffect(Unit) {
        val permission = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
        val granted = permission == PackageManager.PERMISSION_GRANTED
        if (!granted && !asked) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}

/** One of the screens over the room list; [onOver] moves to another one, or back to the list with null. */
@Composable
private fun OverScreen(
    session: Session,
    over: Over?,
    onOver: (Over?) -> Unit,
    open: (String) -> Unit,
    openAt: (String, String) -> Unit,
) {
    val onBack = { onOver(over?.parent) }
    when (over) {
        Over.PROFILE -> ProfileScreen(
            session,
            onBack = onBack,
            routes = ProfileRoutes(
                onNotifications = { onOver(Over.NOTIFICATIONS) },
                onPrivacy = { onOver(Over.PRIVACY) },
            ),
        )

        Over.NOTIFICATIONS -> NotificationsScreen(session, onBack = onBack)

        Over.PRIVACY -> PrivacyScreen(session, onBack = onBack)

        Over.ADD_FRIEND -> AddFriendScreen(session, onBack = onBack, onOpen = open)

        Over.STARRED -> StarredScreen(session, onBack = onBack, onOpen = openAt)

        Over.ARCHIVED -> ArchivedScreen(session, onBack = onBack, onOpen = open)

        Over.NEW_GROUP -> NewGroupScreen(session, onBack = onBack, onCreated = open)

        null -> Unit
    }
}

/** The screens over the room list, each left with back to its [parent], or to the list when it has none. */
private enum class Over(val parent: Over? = null) {
    PROFILE,
    PRIVACY(PROFILE),
    NOTIFICATIONS(PROFILE),
    ADD_FRIEND,
    STARRED,
    ARCHIVED,
    NEW_GROUP,
}

/**
 * The room list, one room, the profile or Add a friend; back returns to the room list, on the tab
 * it showed and at the row it showed, which live here since Home leaves the screen while another one shows.
 */
@Composable
private fun Chats(session: Session) {
    val state by session.state.collectAsState()
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var over by rememberSaveable { mutableStateOf<Over?>(null) }
    var tab by rememberSaveable { mutableStateOf(HomeTab.CHATS) }
    val rooms = remember { RoomListPosition() }
    TakeRequestedRoom(session, state) { selected = it }
    TakeRequestedProfile(session, state) { over = Over.PROFILE }
    val room = selected
    DisposableEffect(room) {
        session.onScreen = room
        onDispose { session.onScreen = null }
    }
    val open: (String) -> Unit = { roomId ->
        over = null
        selected = roomId
    }
    val openAt: (String, String) -> Unit = { roomId, messageId ->
        session.show(roomId, messageId)
        open(roomId)
    }
    val home = @Composable {
        Home(session, homeRoutes(session, rooms, open, openAt) { over = it }, tab, onTab = { tab = it })
    }
    val conversation = @Composable { roomId: String ->
        BackHandler { selected = null }
        Conversation(session, roomId, onBack = { selected = null })
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= WIDE_WINDOW
        when {
            over != null -> {
                BackHandler { over = over?.parent }
                OverScreen(session, over, onOver = { over = it }, open, openAt)
            }

            wide -> CompositionLocalProvider(LocalShownRoom provides room) {
                TwoPanes(home, room?.let { { conversation(it) } })
            }

            room != null -> conversation(room)

            else -> home()
        }
    }
}

/** The narrowest window that shows the rooms and the open room side by side, as tablets and open foldables give. */
private val WIDE_WINDOW = 600.dp

/** The width of the rooms beside an open room. */
private val LIST_PANE = 360.dp

/** The rooms on the start side and the open room beside them, or a word to choose one while none is open. */
@Composable
private fun TwoPanes(list: @Composable () -> Unit, conversation: (@Composable () -> Unit)?) {
    Row(Modifier.fillMaxSize().testTag("two-panes")) {
        Box(Modifier.width(LIST_PANE).fillMaxHeight()) { list() }
        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Box(Modifier.weight(1f).fillMaxHeight()) {
            if (conversation != null) {
                conversation()
            } else {
                Text(
                    stringResource(R.string.chats_choose_room),
                    Modifier.align(Alignment.Center).padding(Spacing.XL),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** Opens a room the app was asked to show, such as from a notification, once the room list holds it. */
@Composable
private fun TakeRequestedRoom(session: Session, state: SessionState, onRoom: (String) -> Unit) {
    LaunchedEffect(state.requestedRoom, state.rooms) {
        val wanted = state.requestedRoom ?: return@LaunchedEffect
        if (state.rooms.any { it.roomId == wanted }) {
            onRoom(wanted)
            session.requestTaken()
        }
    }
}

/** Opens the person's own profile once a tap on their face in a room asked for it. */
@Composable
private fun TakeRequestedProfile(session: Session, state: SessionState, onProfile: () -> Unit) {
    LaunchedEffect(state.requestedProfile) {
        if (!state.requestedProfile) return@LaunchedEffect
        onProfile()
        session.profileTaken()
    }
}

/** Where the room list leads: rooms, the screens over it and the direct chat with a contact. */
private fun homeRoutes(
    session: Session,
    rooms: RoomListPosition,
    open: (String) -> Unit,
    openAt: (String, String) -> Unit,
    onOver: (Over) -> Unit,
) = HomeRoutes(
    onOpen = open,
    onProfile = { onOver(Over.PROFILE) },
    onAddFriend = { onOver(Over.ADD_FRIEND) },
    onStarred = { onOver(Over.STARRED) },
    onArchive = { onOver(Over.ARCHIVED) },
    onNewGroup = { onOver(Over.NEW_GROUP) },
    onMessage = openAt,
    onContact = { contact ->
        session.launch { session.people.openDirect(contact.personId)?.roomId?.let(open) }
    },
    rooms = rooms,
)
