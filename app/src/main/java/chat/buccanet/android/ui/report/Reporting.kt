package chat.buccanet.android.ui.report

import chat.buccanet.android.Session
import chat.buccanet.android.failureText
import uniffi.buccanet_ffi.ChatMessage
import uniffi.buccanet_ffi.Contact
import uniffi.buccanet_ffi.MemberInfo
import uniffi.buccanet_ffi.Report
import uniffi.buccanet_ffi.ReportReason

/**
 * Who is reported, from where: a contact, a member of a room, or the author of one message, whose seq the report
 * quotes. [subject] is a person id, or the device id of a member of [roomId] whose person this phone never learned.
 * [personId] is what Also block blocks, when this phone knows the person.
 */
data class ReportTarget(
    val subject: String,
    val name: String,
    val personId: String?,
    val roomId: String? = null,
    val messageSeq: ULong? = null,
)

fun Contact.reportTarget() = ReportTarget(subject = personId, name = name, personId = personId)

fun MemberInfo.reportTarget(roomId: String) =
    ReportTarget(subject = personId ?: deviceId, name = name, personId = personId, roomId = roomId)

/** The author of [message] as the room's members name it, with the message quoted. */
fun ChatMessage.reportTarget(members: List<MemberInfo>): ReportTarget {
    val author = members.firstOrNull { it.deviceId == senderDeviceId }
    return ReportTarget(
        subject = author?.personId ?: senderDeviceId,
        name = authorName,
        personId = author?.personId,
        roomId = roomId,
        messageSeq = seq,
    )
}

/** The reasons in the order the sheet lists them, with their labels. */
val ReportReasons = listOf(
    ReportReason.SPAM to "Spam",
    ReportReason.HARASSMENT to "Harassment",
    ReportReason.SEXUAL_CONTENT to "Sexual content",
    ReportReason.VIOLENCE to "Violence",
    ReportReason.ILLEGAL_CONTENT to "Illegal content",
    ReportReason.OTHER to "Other",
)

/** What the person filled in on the sheet. */
class ReportForm(val reason: ReportReason, val details: String, val alsoBlock: Boolean)

const val REPORT_SENT = "Report sent. The Buccanet maintainers review it within 24 hours."

/**
 * Sends the report, then blocks the person when the form asks it, and tells the person what happened in the notice.
 * A report that did not go out returns the words of its failure, which the sheet shows while it stays open.
 */
suspend fun Session.sendReport(target: ReportTarget, form: ReportForm): String? {
    val report = Report(
        roomId = target.roomId,
        subject = target.subject,
        reason = form.reason,
        details = form.details.trim().ifEmpty { null },
        messageSeqs = listOfNotNull(target.messageSeq),
    )
    runCatching { people.report(report) }.onFailure { return failureText(it) }
    val personId = target.personId
    if (!form.alsoBlock || personId == null) {
        notify(REPORT_SENT)
        return null
    }
    runCatching { people.block(personId) }
        .onSuccess { notify("$REPORT_SENT ${target.name} is blocked.") }
        .onFailure { notify("$REPORT_SENT ${target.name} could not be blocked. Try Block again.") }
    return null
}
