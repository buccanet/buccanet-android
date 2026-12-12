package chat.buccanet.android

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import uniffi.buccanet_ffi.BuccanetClient
import uniffi.buccanet_ffi.SearchHit
import uniffi.buccanet_ffi.SearchResults
import uniffi.buccanet_ffi.SharedKind

/**
 * How the person organizes rooms and finds messages: pinned, archived, marked unread and locked rooms, lists, and
 * search. Each change applies on every device of the person; the room list reads the rooms again after it.
 */
class Organizer internal constructor(private val session: Session) {
    private val state get() = session.mutable
    private val opened = MutableStateFlow(emptySet<String>())

    /** The locked rooms the person unlocked since the app last came to the front. */
    val unlocked: StateFlow<Set<String>> = opened

    fun unlocked(roomId: String) = opened.update { it + roomId }

    /** The app left the screen: every locked room asks for the phone's unlock again. */
    fun relock() {
        opened.value = emptySet()
    }

    suspend fun pin(roomId: String, pinned: Boolean) = change { it.setRoomPinned(roomId, pinned) }

    suspend fun archive(roomId: String, archived: Boolean) = change { it.setArchived(roomId, archived) }

    suspend fun markUnread(roomId: String, unread: Boolean) = change { it.setMarkedUnread(roomId, unread) }

    suspend fun lock(roomId: String, locked: Boolean) = change { it.setRoomLocked(roomId, locked) }

    suspend fun setLists(roomId: String, lists: List<String>) = change { it.setRoomLists(roomId, lists) }

    /** Keeps archived rooms in the archive when a message arrives, or lets a message bring them back. */
    suspend fun keepArchived(keep: Boolean) {
        val instance = session.client ?: return
        runCatching { session.core { instance.setKeepArchived(keep) } }
            .onSuccess { state.update { it.copy(keepArchived = keep) } }
            .onFailure(session::fail)
        // Whether a room is archived follows the setting, so the list reads the rooms again.
        session.refreshRooms()
    }

    /** Reads the lists and the archive setting, once the device starts. */
    suspend fun load() {
        val instance = session.client ?: return
        val lists = session.core { instance.lists() }
        val keep = session.core { instance.keepArchived() }
        state.update { it.copy(lists = lists, keepArchived = keep) }
    }

    suspend fun createList(name: String) = listChange { it.createList(name) }

    suspend fun renameList(id: String, name: String) = listChange { it.renameList(id, name) }

    suspend fun deleteList(id: String) = listChange { it.deleteList(id) }

    /** Rooms, contacts and messages matching every word of [query], ignoring case and accents. */
    suspend fun search(query: String): SearchResults? {
        val instance = session.client ?: return null
        return runCatching { session.core { instance.search(query) } }.getOrNull()
    }

    /** The messages of one kind matching [query], newest first; an empty query lists every message of that kind. */
    suspend fun searchKind(query: String, kind: SharedKind): List<SearchHit> {
        val instance = session.client ?: return emptyList()
        return runCatching { session.core { instance.searchKind(query, kind) } }.getOrDefault(emptyList())
    }

    /** The matches of one room, oldest first. */
    suspend fun searchRoom(roomId: String, query: String): List<SearchHit> {
        val instance = session.client ?: return emptyList()
        return runCatching { session.core { instance.searchRoom(roomId, query) } }.getOrDefault(emptyList())
    }

    /** The message to jump to for a day, the nearest one when the day has none. */
    suspend fun messageNear(roomId: String, atMs: Long): String? {
        val instance = session.client ?: return null
        return runCatching { session.core { instance.messageNear(roomId, atMs.toULong()) } }.getOrNull()
    }

    private suspend fun change(call: suspend (BuccanetClient) -> Unit) {
        val instance = session.client ?: return
        runCatching { session.core { call(instance) } }.onFailure(session::fail)
        session.refreshRooms()
    }

    private suspend fun listChange(call: suspend (BuccanetClient) -> Any) {
        val instance = session.client ?: return
        runCatching { session.core { call(instance) } }.onFailure(session::fail)
        val lists = session.core { instance.lists() }
        state.update { it.copy(lists = lists) }
    }
}
