package chat.buccanet.android.ui.rooms

import uniffi.buccanet_ffi.JoinPending
import uniffi.buccanet_ffi.SharedKind
import chat.buccanet.android.ui.roominfo.SharedKindWords
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.SessionState
import chat.buccanet.android.ui.KeepTopInView
import chat.buccanet.android.ui.RoomListPosition
import chat.buccanet.android.ui.RoomRow
import chat.buccanet.android.ui.WaitingDeviceRow
import chat.buccanet.android.ui.invitations.invitationItems
import chat.buccanet.android.ui.joinCards
import chat.buccanet.android.ui.joinRequestItems
import chat.buccanet.android.ui.theme.SectionTitle
import chat.buccanet.android.ui.theme.Spacing

/** The space under the last row, kept free of the New room button. */
private val UnderFab = 96.dp

/** Where the room list leads besides a room: the devices, the archive, a message found, and a contact found. */
class RoomRoutes(
    val onOpen: (String) -> Unit,
    val onDevices: () -> Unit,
    val onArchive: () -> Unit,
    val search: SearchRoutes,
)

/**
 * The rooms of this device under one search field and the filter chips: the devices and people waiting, the
 * invitations, the archive's entry, then the rooms the filter keeps. While the field has focus, chips of kinds of
 * message replace the filters; typing or choosing a kind shows what matches instead, and Back leaves the search.
 */
@Composable
fun RoomsPane(session: Session, position: RoomListPosition, routes: RoomRoutes) {
    val state by session.state.collectAsState()
    val handling = rememberRoomHandling(session)
    var focused by remember { mutableStateOf(false) }
    val query = position.query.text.toString().trim()
    val kind = position.kind
    val searching = query.isNotEmpty() || kind != null
    BackHandler(enabled = searching) {
        position.kind = null
        position.query.clearText()
    }
    Column(Modifier.fillMaxSize()) {
        // The kind chips stay while focus is anywhere in the search, so Tab from the field reaches them.
        Column(Modifier.onFocusChanged { focused = it.hasFocus }) {
            SearchField(position.query)
            if (focused || searching) KindChips(kind) { position.kind = it }
        }
        when {
            kind != null -> KindResultsList(session, state, query, kind, routes.search)

            query.isNotEmpty() -> SearchResultsList(session, state, query, routes.search)

            else -> {
                val chips =
                    ChipActions(
                        onFilter = { position.filter = it },
                        onNewList = handling::newList,
                        onEditList = handling::editList,
                    )
                if (!focused) FilterChips(state.lists, position.filter, chips)
                RoomRows(session, state, position, routes, handling.actions)
            }
        }
    }
    RoomHandlingDialogs(session, state, handling)
}

@Composable
private fun SearchField(query: TextFieldState) {
    OutlinedTextField(
        state = query,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.L, vertical = Spacing.XS).testTag("search"),
        placeholder = { Text(stringResource(R.string.search_placeholder)) },
        leadingIcon = { Icon(painterResource(R.drawable.ic_search), null) },
        lineLimits = TextFieldLineLimits.SingleLine,
        shape = MaterialTheme.shapes.extraLarge,
    )
}

@Composable
private fun RoomRows(
    session: Session,
    state: SessionState,
    position: RoomListPosition,
    routes: RoomRoutes,
    actions: RoomActions,
) {
    val above =
        RowsAbove(
            waitingDevices = state.pending.filter { it.code != null },
            joins = state.joinCards(),
            invitations = state.invitations,
            joining = state.waitingJoins,
        )
    val archived = if (position.filter == RoomFilter.All) state.rooms.archive() else emptyList()
    val content = RoomRowsContent(above, archived, state.rooms.filtered(position.filter))
    KeepTopInView(position, content.topKey)
    val chatsTitle = stringResource(R.string.rooms_chats)
    val invitationsTitle = stringResource(R.string.rooms_invitations)
    LazyColumn(state = position.list, contentPadding = PaddingValues(bottom = UnderFab)) {
        items(above.waitingDevices, key = { it.requestId }) { request -> WaitingDeviceRow(request, routes.onDevices) }
        joinRequestItems(session, state)
        if (above.invitations.isNotEmpty()) item(key = INVITATIONS_HEADER) { SectionTitle(invitationsTitle) }
        invitationItems(session, above.invitations)
        items(above.joining, key = ::joiningKey) { request -> JoiningRow(request) }
        if (archived.isNotEmpty()) item(key = ARCHIVE_ENTRY) { ArchiveEntry(archived.size, routes.onArchive) }
        if (above.any && content.rooms.isNotEmpty()) item(key = ROOMS_HEADER) { SectionTitle(chatsTitle) }
        items(content.rooms, key = { it.roomId }) { room -> RoomRow(state, room, routes.onOpen, actions) }
        if (content.rooms.isEmpty()) item(key = NO_ROOMS) { EmptyFilter(state.rooms.isEmpty()) }
    }
}

/** A room this device asked to join, by its name, until an admin lets it in or turns the request down. */
@Composable
private fun JoiningRow(request: JoinPending) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Spacing.L, vertical = Spacing.M).testTag("joining"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.L),
    ) {
        Icon(painterResource(R.drawable.ic_schedule), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column {
            Text(
                request.title ?: stringResource(R.string.rooms_untitled),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                stringResource(R.string.rooms_joining),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The way into the archive, at the top of the list, with how many rooms it holds. */
@Composable
private fun ArchiveEntry(count: Int, onOpen: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(horizontal = Spacing.L, vertical = Spacing.M)
            .testTag("archive-entry"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.L),
    ) {
        Icon(painterResource(R.drawable.ic_archive), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(stringResource(R.string.archive_title), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        Text("$count", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** No room at all, or none under the chosen filter. */
@Composable
private fun EmptyFilter(noRooms: Boolean) {
    val title = if (noRooms) R.string.rooms_empty_title else R.string.filter_empty_title
    val body = if (noRooms) R.string.rooms_empty_body else R.string.filter_empty_body
    Column(
        Modifier.fillMaxWidth().padding(Spacing.XXL),
        verticalArrangement = Arrangement.spacedBy(Spacing.M),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(title), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(
            stringResource(body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** The kinds of message a search can keep to; a tap on the chosen one searches everything again. */
@Composable
private fun KindChips(kind: SharedKind?, onKind: (SharedKind?) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = Spacing.L)
            .testTag("search-kinds"),
        horizontalArrangement = Arrangement.spacedBy(Spacing.S),
    ) {
        SharedKindWords.forEach { (each, words) ->
            FilterChip(
                selected = kind == each,
                onClick = { onKind(if (kind == each) null else each) },
                label = { Text(stringResource(words)) },
            )
        }
    }
}
