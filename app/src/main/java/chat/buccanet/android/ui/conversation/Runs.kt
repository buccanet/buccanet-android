package chat.buccanet.android.ui.conversation

import chat.buccanet.android.ui.Face
import chat.buccanet.android.ui.localTime
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import uniffi.buccanet_ffi.Activity
import uniffi.buccanet_ffi.ChatMessage
import uniffi.buccanet_ffi.DeviceKind
import uniffi.buccanet_ffi.MemberInfo
import uniffi.buccanet_ffi.Presence
import uniffi.buccanet_ffi.RoomInfo

/**
 * One message as the conversation lays it out. A run is the messages one sender wrote in a row on
 * one day; [day] is set on the message that opens a day.
 */
data class MessageRow(val message: ChatMessage, val firstInRun: Boolean, val lastInRun: Boolean, val day: LocalDate?)

fun messageRows(messages: List<ChatMessage>, zone: ZoneId): List<MessageRow> {
    val days = messages.map { localTime(it.at, zone).toLocalDate() }
    fun sameRun(a: Int, b: Int) = days[a] == days[b] && messages[a].senderDeviceId == messages[b].senderDeviceId
    return messages.mapIndexed { index, message ->
        val opensDay = index == 0 || days[index] != days[index - 1]
        MessageRow(
            message = message,
            firstInRun = index == 0 || !sameRun(index - 1, index),
            lastInRun = index == messages.lastIndex || !sameRun(index, index + 1),
            day = days[index].takeIf { opensDay },
        )
    }
}

/** The devices of the person using this phone in a room: this one and the others of the same person. */
fun myDevices(room: RoomInfo, myDeviceId: String): Set<String> {
    val person = room.members.firstOrNull { it.deviceId == myDeviceId }?.personId
    val others = room.members.filter { person != null && it.personId == person }.map { it.deviceId }
    return others.toSet() + myDeviceId
}

/** The furthest message someone else read; my texts up to it show as read. */
fun readByOthers(activity: List<Activity>, mine: Set<String>): ULong =
    activity.filter { it.deviceId !in mine }.maxOfOrNull { it.readSeq ?: 0UL } ?: 0UL

/**
 * A member who is busy right now: an agent at work, or someone typing. [step] is what an agent at
 * work says it does, such as `Drafting release notes`.
 */
data class LiveMember(
    val deviceId: String,
    val name: String,
    val kind: DeviceKind,
    val photo: String?,
    val working: Boolean,
    val step: String? = null,
)

fun LiveMember.face() = Face(name, kind, deviceId, photo)

/** The face of a message's author, with the photo the room's member list carries for its device. */
fun ChatMessage.authorFace(members: Map<String, MemberInfo>) =
    Face(authorName, authorKind, senderDeviceId, members[senderDeviceId]?.photo)

fun liveMembers(room: RoomInfo, activity: List<Activity>, mine: Set<String>): List<LiveMember> =
    activity.filter { it.deviceId !in mine && (it.presence == Presence.WORKING || it.typing) }.mapNotNull { busy ->
        room.members.firstOrNull { it.deviceId == busy.deviceId }?.let { member ->
            val working = busy.presence == Presence.WORKING
            val step = busy.step.takeIf { working }
            LiveMember(member.deviceId, member.name, member.kind, member.photo, working, step)
        }
    }

/** What a live member's Everyday line says: `Claude · Drafting release notes` once an agent names its step. */
fun LiveMember.status(): String = when {
    step != null -> "$name · $step"
    working -> "$name is working on it"
    else -> "$name is typing"
}

/** What a live member's Terminal line runs: `drafting release notes`, `working on it` or `typing`. */
fun LiveMember.command(): String = step?.let(::terminalStep) ?: if (working) "working on it" else "typing"

/**
 * A step as a Terminal command: its first letter lowered unless it opens an acronym, as in
 * `README updates`, and its closing dots or ellipsis dropped, since the line adds its own.
 */
fun terminalStep(step: String): String {
    val trimmed = step.trim().trimEnd('.', '…').trimEnd()
    val acronym = trimmed.length > 1 && trimmed[1].isUpperCase()
    return if (acronym) trimmed else trimmed.replaceFirstChar { it.lowercaseChar() }
}

/** A text on its way to the relay, shown at the end of the conversation until the relay takes it. */
class Outgoing(val text: String) {
    val id = UUID.randomUUID().toString()
}

/** The names under the room title: the other members once each, then you. */
fun memberNames(room: RoomInfo, mine: Set<String>, terminal: Boolean): String {
    val others = room.members.filter { it.deviceId !in mine }.distinctBy { it.personId ?: it.deviceId }
    val names = others.map { member ->
        if (!terminal) member.name else handle(member.name) + if (member.kind == DeviceKind.AGENT) " [ai]" else ""
    }
    if (names.isEmpty()) return if (terminal) "only you" else "Only you"
    return (names + "you").joinToString(", ")
}

/** A Terminal handle: the name in lowercase, its words joined. */
fun handle(name: String): String = name.trim().lowercase().split(Regex("\\s+")).joinToString("-")
