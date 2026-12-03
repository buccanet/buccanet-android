package chat.buccanet.android.ui

import uniffi.buccanet_ffi.Contact
import uniffi.buccanet_ffi.RoomInfo

/**
 * The name the app shows: the room's title, or for a direct chat the other person's name, from
 * the members once they joined and from the contacts before.
 */
fun RoomInfo.displayName(contacts: List<Contact>): String? =
    title ?: peer?.let { person ->
        members.firstOrNull { it.personId == person }?.name ?: contacts.firstOrNull { it.personId == person }?.name
    }
