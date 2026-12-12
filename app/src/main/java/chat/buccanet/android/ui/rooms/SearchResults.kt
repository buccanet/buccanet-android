package chat.buccanet.android.ui.rooms

import uniffi.buccanet_ffi.SharedKind
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.SessionState
import chat.buccanet.android.ui.displayName
import chat.buccanet.android.ui.theme.SectionTitle
import chat.buccanet.android.ui.theme.Spacing
import kotlinx.coroutines.delay
import uniffi.buccanet_ffi.Contact
import uniffi.buccanet_ffi.SearchHit
import uniffi.buccanet_ffi.SearchResults
import uniffi.buccanet_ffi.TextRange

/** The pause in typing after which the search runs, so each key does not start one. */
private const val SEARCH_PAUSE_MS = 150L

/** Where a search result leads: a room, a contact's direct chat, or a message in its room. */
class SearchRoutes(
    val onRoom: (String) -> Unit,
    val onContact: (Contact) -> Unit,
    val onMessage: (String, String) -> Unit,
)

/**
 * A text with the stretches a search matched in bold and in [accent]. The ranges count UTF-16 code units, which is
 * how Kotlin strings count, so they apply as they come; a range past the end is cut to it.
 */
fun highlighted(text: String, ranges: List<TextRange>, accent: Color): AnnotatedString = buildAnnotatedString {
    append(text)
    ranges.forEach { range ->
        val start = range.start.toInt().coerceIn(0, text.length)
        val end = range.end.toInt().coerceIn(start, text.length)
        addStyle(SpanStyle(color = accent, fontWeight = FontWeight.Bold), start, end)
    }
}

/**
 * What matches the words typed, as they are typed: rooms, contacts, then messages, newest first. A locked room's
 * messages say Locked in place of their text.
 */
@Composable
fun SearchResultsList(session: Session, state: SessionState, query: String, routes: SearchRoutes) {
    var results by remember { mutableStateOf<SearchResults?>(null) }
    LaunchedEffect(query) {
        delay(SEARCH_PAUSE_MS)
        results = session.organizer.search(query)
    }
    val found = results ?: return
    if (found.rooms.isEmpty() && found.contacts.isEmpty() && found.messages.isEmpty()) {
        Text(
            stringResource(R.string.search_nothing, query),
            Modifier.fillMaxWidth().padding(Spacing.XXL).testTag("search-empty"),
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    LazyColumn(Modifier.fillMaxSize().testTag("search-results"), contentPadding = PaddingValues(bottom = Spacing.XXL)) {
        roomResults(found, state, routes)
        contactResults(found, routes)
        messageResults(found, state, routes)
    }
}

/**
 * The messages of one kind that match the words typed, newest first; with no words, every message of that kind. The
 * words stay in the field while the kind changes.
 */
@Composable
fun KindResultsList(session: Session, state: SessionState, query: String, kind: SharedKind, routes: SearchRoutes) {
    var hits by remember { mutableStateOf<List<SearchHit>?>(null) }
    LaunchedEffect(query, kind) {
        delay(SEARCH_PAUSE_MS)
        hits = session.organizer.searchKind(query, kind)
    }
    val found = hits ?: return
    if (found.isEmpty()) {
        Text(
            if (query.isEmpty()) {
                stringResource(R.string.search_kind_nothing)
            } else {
                stringResource(
                    R.string.search_nothing,
                    query,
                )
            },
            Modifier.fillMaxWidth().padding(Spacing.XXL).testTag("search-empty"),
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    LazyColumn(Modifier.fillMaxSize().testTag("search-results"), contentPadding = PaddingValues(bottom = Spacing.XXL)) {
        items(found, key = { "message-${it.message.roomId}-${it.message.id}" }) { hit ->
            MessageResult(hit, state, routes)
        }
    }
}

private fun LazyListScope.roomResults(found: SearchResults, state: SessionState, routes: SearchRoutes) {
    if (found.rooms.isEmpty()) return
    item(key = "rooms-title") { SectionTitle(stringResource(R.string.search_rooms)) }
    items(found.rooms, key = { "room-${it.roomId}" }) { room ->
        val name = room.displayName(state.contacts) ?: stringResource(R.string.rooms_untitled)
        ResultRow(name, null, "search-room") { routes.onRoom(room.roomId) }
    }
}

private fun LazyListScope.contactResults(found: SearchResults, routes: SearchRoutes) {
    if (found.contacts.isEmpty()) return
    item(key = "contacts-title") { SectionTitle(stringResource(R.string.search_contacts)) }
    items(found.contacts, key = { "contact-${it.personId}" }) { contact ->
        ResultRow(contact.name, null, "search-contact") { routes.onContact(contact) }
    }
}

private fun LazyListScope.messageResults(found: SearchResults, state: SessionState, routes: SearchRoutes) {
    if (found.messages.isEmpty()) return
    item(key = "messages-title") { SectionTitle(stringResource(R.string.search_messages)) }
    items(found.messages, key = { "message-${it.message.roomId}-${it.message.id}" }) { hit ->
        MessageResult(hit, state, routes)
    }
}

@Composable
private fun MessageResult(hit: SearchHit, state: SessionState, routes: SearchRoutes) {
    val message = hit.message
    val room = state.rooms.firstOrNull { it.roomId == message.roomId }
    val roomName = room?.displayName(state.contacts) ?: stringResource(R.string.rooms_untitled)
    val title = stringResource(R.string.starred_where, message.authorName, roomName)
    val accent = MaterialTheme.colorScheme.primary
    val body = if (room?.locked == true) {
        AnnotatedString(stringResource(R.string.room_locked_preview))
    } else {
        highlighted(message.text, hit.ranges, accent)
    }
    ResultRow(title, body, "search-message") { routes.onMessage(message.roomId, message.id) }
}

@Composable
private fun ResultRow(title: String, body: AnnotatedString?, tag: String, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = Spacing.L, vertical = Spacing.M)
            .testTag(tag),
        verticalArrangement = Arrangement.spacedBy(Spacing.XXS),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (body != null) {
            Text(
                body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
