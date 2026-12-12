package chat.buccanet.android.ui.conversation

import chat.buccanet.android.ui.Face
import chat.buccanet.android.ui.localTime
import java.time.LocalDate
import java.time.ZoneId
import uniffi.buccanet_ffi.Activity
import uniffi.buccanet_ffi.ChatMessage
import uniffi.buccanet_ffi.DeviceKind
import uniffi.buccanet_ffi.MemberInfo
import uniffi.buccanet_ffi.Presence
import uniffi.buccanet_ffi.RoomInfo

/**
 * One message as the conversation lays it out. A run is the messages one sender wrote in a row on one day, and the
 * unread separator or a line of what happened in the room starts a new one. [day] is set on the message that opens a day, [unreadStart] on the first message
 * the person had not read when the room opened.
 */
data class MessageRow(
    val message: ChatMessage,
    val firstInRun: Boolean,
    val lastInRun: Boolean,
    val day: LocalDate?,
    val unreadStart: Boolean = false,
)

/** Lays the messages out in runs. The whole list is laid out again whenever a page or a message joins it. */
fun messageRows(messages: List<ChatMessage>, zone: ZoneId, unreadFrom: ULong? = null): List<MessageRow> {
    val days = messages.map { localTime(it.at, zone).toLocalDate() }
    val unreadIndex = unreadFrom?.let { seq -> messages.indexOfFirst { it.seq == seq } } ?: -1
    fun sameRun(a: Int, b: Int) = days[a] == days[b] && b != unreadIndex &&
        messages[a].system == null && messages[b].system == null &&
        messages[a].senderDeviceId == messages[b].senderDeviceId
    return messages.mapIndexed { index, message ->
        val opensDay = index == 0 || days[index] != days[index - 1]
        MessageRow(
            message = message,
            firstInRun = index == 0 || !sameRun(index - 1, index),
            lastInRun = index == messages.lastIndex || !sameRun(index, index + 1),
            day = days[index].takeIf { opensDay },
            unreadStart = index == unreadIndex,
        )
    }
}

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
    /** Recording a voice message, which the header says apart from typing. */
    val recording: Boolean = false,
)

fun LiveMember.face() = Face(name, kind, deviceId, photo)

/** The face of a message's author, with the photo the room's member list carries for its device. */
fun ChatMessage.authorFace(members: Map<String, MemberInfo>) =
    Face(authorName, authorKind, senderDeviceId, members[senderDeviceId]?.photo)

/**
 * The other members busy now, agents at work and people typing or recording a voice message, none of the person's own
 * devices.
 */
fun liveMembers(room: RoomInfo, activity: List<Activity>): List<LiveMember> {
    val others = room.members.filterNot { it.own }.associateBy { it.deviceId }
    return activity.filter { it.presence == Presence.WORKING || it.typing || it.recording }.mapNotNull { busy ->
        others[busy.deviceId]?.let { member ->
            val working = busy.presence == Presence.WORKING
            val step = busy.step.takeIf { working }
            LiveMember(member.deviceId, member.name, member.kind, member.photo, working, step, busy.recording)
        }
    }
}

/** Whether the other person of a direct chat shares that it is online now; the core lets old presence expire. */
fun peerOnline(room: RoomInfo, activity: List<Activity>): Boolean {
    val peer = room.peer ?: return false
    val devices = room.members.filter { !it.own && (it.personId == peer || it.deviceId == peer) }.map { it.deviceId }
    return activity.any { it.deviceId in devices && it.presence == Presence.ONLINE }
}

/**
 * A step as a Terminal command: its first letter lowered unless it opens an acronym, as in
 * `README updates`, and its closing dots or ellipsis dropped, since the line adds its own.
 */
fun terminalStep(step: String): String {
    val trimmed = step.trim().trimEnd('.', '…').trimEnd()
    val acronym = trimmed.length > 1 && trimmed[1].isUpperCase()
    return if (acronym) trimmed else trimmed.replaceFirstChar { it.lowercaseChar() }
}

/** The other members of a room once each, one entry per person. */
fun otherMembers(room: RoomInfo): List<MemberInfo> =
    room.members.filterNot { it.own }.distinctBy { it.personId ?: it.deviceId }

/** A Terminal handle: the name in lowercase, its words joined. */
fun handle(name: String): String = name.trim().lowercase().split(Regex("\\s+")).joinToString("-")

/** A first name for a room list preview in a group: the first word of the member's name. */
fun firstName(name: String): String = name.trim().substringBefore(' ').ifEmpty { name }
