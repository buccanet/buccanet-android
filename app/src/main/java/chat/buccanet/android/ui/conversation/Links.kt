package chat.buccanet.android.ui.conversation

/** What a link found in a message opens. */
enum class LinkType { WEB, EMAIL, PHONE }

/** A link found in a message: where it sits in the text, what it opens, and the address it opens. */
data class FoundLink(val start: Int, val end: Int, val kind: LinkType, val target: String)

private val Web = Regex("""(?i)\b(?:https?://|www\.)[^\s<>"]+""")

/** One label of a domain name, such as `buccanet` in `buccanet.com`. */
private const val DOMAIN_LABEL = """[a-z0-9](?:[a-z0-9-]*[a-z0-9])?"""
private val Email = Regex("""(?i)\b[a-z0-9._%+-]+@$DOMAIN_LABEL(?:\.$DOMAIN_LABEL)*\.[a-z]{2,}\b""")
private val Phone = Regex("""(?<![\w+])\+?\d[\d ().-]{5,}\d(?!\w)""")

/** A phone number has 9 to 15 digits, or 7 and more after a `+`, which keeps short counts and prices out. */
private val PhoneDigits = 9..15
private val IntlPhoneDigits = 7..15

/** A date such as 2026-12-11, which reads like digits and separators without being a number to call. */
private val IsoDate = Regex("""\d{4}-\d{2}-\d{2}""")

private fun isPhone(candidate: String): Boolean {
    val digits = candidate.count { it.isDigit() }
    val range = if (candidate.startsWith('+')) IntlPhoneDigits else PhoneDigits
    return digits in range && !IsoDate.containsMatchIn(candidate)
}

/** Punctuation that closes a sentence, kept out of the end of a web address. */
private const val CLOSING = ".,;:!?'\"…"

/**
 * The web addresses, email addresses and phone numbers of a message, in the order they appear. Punctuation that
 * ends the sentence stays out of a link, and a closing bracket stays out unless the address opened it, as in a
 * Wikipedia link.
 */
fun findLinks(text: String): List<FoundLink> {
    val found = mutableListOf<FoundLink>()
    fun free(range: IntRange) = found.none { range.first < it.end && it.start <= range.last }
    Web.findAll(text).forEach { match ->
        val end = match.range.first + trimWebEnd(match.value).length
        val address = text.substring(match.range.first, end)
        val target = if (address.startsWith("www.", ignoreCase = true)) "https://$address" else address
        if (address.length > "www.".length) found += FoundLink(match.range.first, end, LinkType.WEB, target)
    }
    Email.findAll(text).filter { free(it.range) }.forEach { match ->
        found += FoundLink(match.range.first, match.range.last + 1, LinkType.EMAIL, "mailto:${match.value}")
    }
    Phone.findAll(text).filter { free(it.range) && isPhone(it.value) }.forEach { match ->
        val digits = match.value.filter { it.isDigit() || it == '+' }
        found += FoundLink(match.range.first, match.range.last + 1, LinkType.PHONE, "tel:$digits")
    }
    return found.sortedBy { it.start }
}

/** Drops closing punctuation, and closing brackets that the address itself did not open. */
private fun trimWebEnd(address: String): String {
    var end = address.length
    while (end > 0) {
        val last = address[end - 1]
        val unbalanced = when (last) {
            ')' -> address.take(end).count { it == '(' } < address.take(end).count { it == ')' }
            ']' -> address.take(end).count { it == '[' } < address.take(end).count { it == ']' }
            else -> false
        }
        if (last !in CLOSING && !unbalanced) break
        end--
    }
    return address.take(end)
}
