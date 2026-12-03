package chat.buccanet.android.ui

import uniffi.buccanet_ffi.RoomInfo

/** The name the app shows: the room's title, or for a direct chat the other person's name. */
fun RoomInfo.displayName(): String? =
    title ?: peer?.let { person -> members.firstOrNull { it.personId == person }?.name }
