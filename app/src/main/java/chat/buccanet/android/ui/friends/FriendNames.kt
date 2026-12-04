package chat.buccanet.android.ui.friends

import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime

/** What the add field holds: a contact link, whose card travels in its fragment, or a friend name. */
sealed interface FriendTarget {
    data class Link(val link: String) : FriendTarget

    /** A name such as `@funnyMonkey`; the core reads it in any case, with or without `@`. */
    data class Name(val name: String) : FriendTarget
}

fun friendTarget(input: String): FriendTarget? {
    val text = input.trim()
    if (text.isEmpty()) return null
    return if ("/contact#" in text) FriendTarget.Link(text) else FriendTarget.Name(text)
}

/** When a friend name expires, from the RFC 3339 time the core returns. */
fun expiryOf(expiresAt: String): Instant = OffsetDateTime.parse(expiresAt).toInstant()

/** The time a friend name has left, as `9:41`, or null once it expired. */
fun timeLeft(expiry: Instant, now: Instant): String? {
    val seconds = Duration.between(now, expiry).seconds
    if (seconds <= 0) return null
    return "%d:%02d".format(seconds / 60, seconds % 60)
}
