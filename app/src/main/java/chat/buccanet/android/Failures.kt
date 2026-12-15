package chat.buccanet.android

import androidx.annotation.StringRes
import uniffi.buccanet_ffi.BuccanetException

/** The relay could not be reached at all. */
const val NETWORK = "network"

/** Something in front of the relay answered in its place, such as a proxy or a firewall. */
const val RELAY_UNAVAILABLE = "relay_unavailable"

/** The relay refused a join because the room holds its maximum of members. */
const val ROOM_FULL = "room_full"

/** The relay counted too many tries from this device or its address in a short time, such as friend name claims. */
const val RATE_LIMITED = "rate_limited"

/** The device asked to join a room it is already in. */
const val ALREADY_MEMBER = "already_member"

/** No card waits under the friend name because it was claimed already, it expired, or it was mistyped. */
const val HANDLE_UNKNOWN = "handle_unknown"

/** The device was made admin a moment ago and is still making its admin key. */
const val ADMIN_PENDING = "admin_pending"

/** An attachment is over the core's size limit. */
const val ATTACHMENT_TOO_LARGE = "attachment_too_large"

/** The relay holds nothing under what was asked for, as an invite that never existed. */
const val NOT_FOUND = "not_found"

/** What was given cannot be read, as a link that is no Buccanet link. */
const val INVALID_INPUT = "invalid_input"

/** The member the only admin names to take the role, whose person card this device does not hold yet. */
const val SUCCESSOR_NOT_READY = "successor_not_ready"

/** An invite link that expired or that an admin revoked. */
const val INVITE_EXPIRED = "invite_expired"

/** Returns the stable code of a core failure, or null for a failure that carries none. */
fun Throwable.failureCode(): String? = (this as? BuccanetException.Failed)?.code

/**
 * Returns the resource id of the sentence the app shows for a failed call. The core writes its `reason` for
 * developers, so the person reads a sentence chosen from the stable code.
 */
@StringRes
fun failureText(error: Throwable): Int = when (error.failureCode()) {
    NETWORK -> R.string.failure_network
    RELAY_UNAVAILABLE -> R.string.failure_relay_unavailable
    ROOM_FULL -> R.string.failure_room_full
    RATE_LIMITED -> R.string.failure_rate_limited
    ALREADY_MEMBER -> R.string.failure_already_member
    HANDLE_UNKNOWN -> R.string.failure_handle_unknown
    ADMIN_PENDING -> R.string.failure_admin_pending
    ATTACHMENT_TOO_LARGE -> R.string.failure_attachment_too_large
    INVITE_EXPIRED -> R.string.failure_invite_expired
    else -> R.string.failure_generic
}
