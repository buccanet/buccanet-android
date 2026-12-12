package chat.buccanet.android.ui

import uniffi.buccanet_ffi.RoomInfo

/**
 * The name the app shows, as the core names a room: its title, or for a direct chat the other person's name, from the
 * members once they joined and from the person's card before.
 */
fun RoomInfo.displayName(): String? = title ?: peer?.let { person ->
    members.firstOrNull { it.personId == person }?.name ?: peerName
}
