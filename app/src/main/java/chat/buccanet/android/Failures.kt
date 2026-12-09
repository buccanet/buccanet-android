package chat.buccanet.android

import uniffi.buccanet_ffi.BuccanetException

/** The relay could not be reached at all. */
const val NETWORK = "network"

/** Something in front of the relay answered in its place, such as a proxy or a firewall. */
const val RELAY_UNAVAILABLE = "relay_unavailable"

/** The relay refused a join because the room holds its maximum of members. */
const val ROOM_FULL = "room_full"

/** Too many tries from this device or its address in a short time, such as friend name claims. */
const val RATE_LIMITED = "rate_limited"

/** The device asked to join a room it is already in. */
const val ALREADY_MEMBER = "already_member"

/** No card waits under the friend name: it was claimed already, it expired, or it was mistyped. */
const val HANDLE_UNKNOWN = "handle_unknown"

/** The stable code of a core failure, or null for a failure that carries none. */
fun Throwable.failureCode(): String? = (this as? BuccanetException.Failed)?.code

/**
 * What the app says about a failed call. The core's `reason` is written for developers, so the
 * person reads a sentence chosen from the stable code.
 */
fun failureText(error: Throwable): String = when (error.failureCode()) {
    NETWORK -> "Buccanet can't reach the relay right now. It keeps trying and catches up when you're back online."
    RELAY_UNAVAILABLE -> "The relay isn't answering right now. Try again in a moment."
    ROOM_FULL -> "This room is full."
    RATE_LIMITED -> "Too many tries for now. Try again in a while."
    ALREADY_MEMBER -> "You're already in this room."
    HANDLE_UNKNOWN ->
        "That name was used, expired or mistyped. Ask your friend for a new one: a name works once, for 10 minutes."
    else -> "That didn't work. Try again."
}
