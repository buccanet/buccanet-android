package chat.buccanet.android

import uniffi.buccanet_ffi.InviteLinkInfo
import uniffi.buccanet_ffi.defaultRoomPolicy
import uniffi.buccanet_ffi.RoomPolicy
import uniffi.buccanet_ffi.GroupDraft
import uniffi.buccanet_ffi.BuccanetClient
import uniffi.buccanet_ffi.ChatMessage
import uniffi.buccanet_ffi.EventInfo
import uniffi.buccanet_ffi.RoomInfo
import uniffi.buccanet_ffi.RsvpAnswer
import uniffi.buccanet_ffi.MemberInfo
import uniffi.buccanet_ffi.SettingsEdit
import uniffi.buccanet_ffi.SharedKind

/** A poll as the person wrote it: its question, its options, whether several answers count, and how long it stays open. */
data class PollDraft(val question: String, val options: List<String>, val multiple: Boolean, val openForMs: Long?)

/** The most members a room made on this phone takes. */
private const val ROOM_MAX_MEMBERS = 32u

/**
 * What a room gathers beyond texts and how its admins run it: polls and events with one answer per person, the
 * making of a group, the room's settings, description and photo, what was shared in it, and the safety numbers that
 * check its members.
 */
class Gatherings internal constructor(private val session: Session) {
    private val conversations get() = session.conversations

    /** Sends a poll; one with a time to stay open closes by itself that long from now. */
    suspend fun poll(roomId: String, draft: PollDraft) {
        val closesAt = draft.openForMs?.let { (System.currentTimeMillis() + it).toULong() }
        sent { it.queuePollClosing(roomId, draft.question, draft.options, draft.multiple, closesAt) }
    }

    /** Gives a poll of the person a new question within the edit window; its answers stay. */
    suspend fun editPoll(message: ChatMessage, question: String) =
        changed { it.editPoll(message.roomId, message.id, question) }

    /** The person's choices in a poll, by option index; an empty list takes the answer back. */
    suspend fun vote(message: ChatMessage, choices: List<Int>) =
        changed { it.vote(message.roomId, message.id, choices.map(Int::toUInt)) }

    suspend fun closePoll(message: ChatMessage) = changed { it.closePoll(message.roomId, message.id) }

    suspend fun event(roomId: String, event: EventInfo) = sent { it.queueEvent(roomId, event) }

    suspend fun rsvp(message: ChatMessage, answer: RsvpAnswer) = changed { it.rsvp(message.roomId, message.id, answer) }

    /** Changes an event, or cancels it with `cancelled` set; every member's card follows. */
    suspend fun updateEvent(message: ChatMessage, event: EventInfo) =
        changed { it.updateEvent(message.roomId, message.id, event) }

    /**
     * Makes a group from what the person chose step by step, given the policy a new room starts from. The core checks
     * everything before the room exists and invites the persons through their mailboxes.
     */
    suspend fun createGroup(draft: (RoomPolicy) -> GroupDraft): RoomInfo? {
        val instance = session.client ?: return null
        val policy = session.core { defaultRoomPolicy() }.copy(maxMembers = ROOM_MAX_MEMBERS)
        val room = session.core { instance.createGroup(draft(policy)) }
        session.refreshRooms()
        return room
    }

    /** Changes the settings only admins change; a null field keeps its setting. */
    suspend fun settings(roomId: String, edit: SettingsEdit) = room { it.setRoomSettings(roomId, edit) }

    /** Renames a room; every member, this admin included, sees the line that says so. */
    suspend fun rename(roomId: String, title: String) = room { it.renameRoom(roomId, title) }

    suspend fun describe(roomId: String, description: String) = room { it.setRoomDescription(roomId, description) }

    /** Sets the room's photo: a square JPEG under 64 KB. */
    suspend fun photo(roomId: String, bytes: ByteArray) = room { it.setRoomPhoto(roomId, bytes) }

    /** The room's photo, when it has one the phone holds. */
    suspend fun roomPhoto(roomId: String): ByteArray? {
        val instance = session.client ?: return null
        return runCatching { session.core { instance.roomPhoto(roomId) } }.getOrNull()
    }

    /** The messages of a room that carry one kind of thing: photos and videos, files, voice, links or polls. */
    suspend fun shared(roomId: String, kind: SharedKind): List<ChatMessage> {
        val instance = session.client ?: return emptyList()
        return runCatching { session.core { instance.sharedInRoom(roomId, kind) } }.getOrDefault(emptyList())
    }

    /**
     * Leaves a room: its messages stop and its keys are deleted; the history on this phone goes with them. The only
     * admin of a group names a [successor] first, who takes the role before this device leaves.
     */
    suspend fun leave(roomId: String, successor: MemberInfo? = null) {
        val instance = session.client ?: return
        runCatching {
            session.core {
                if (successor == null) {
                    instance.leaveRoom(roomId)
                } else {
                    instance.leaveRoomHandingOver(roomId, successor.deviceId)
                }
            }
        }.onFailure { error ->
            // A successor whose person card this phone does not hold yet cannot receive the admin key.
            if (successor != null && error.failureCode() == SUCCESSOR_NOT_READY) {
                session.notify(R.string.leave_successor_unready, successor.name)
            } else {
                session.fail(error)
            }
        }
        session.refreshRooms()
    }

    /** Makes a member admin of a room, or dismisses it as admin; the room's line says so. */
    suspend fun setAdmin(roomId: String, deviceId: String, admin: Boolean) =
        room { it.setAdmin(roomId, deviceId, admin) }

    /** Removes a member from a room, as an admin; the room's line says they left. */
    suspend fun removeMember(roomId: String, deviceId: String) {
        val instance = session.client ?: return
        runCatching { session.core { instance.removeMember(roomId, deviceId) } }.onFailure(session::fail)
        session.refreshRooms()
    }

    /** The invite links this device made for a room that still work, newest first. */
    suspend fun inviteLinks(roomId: String): List<InviteLinkInfo> {
        val instance = session.client ?: return emptyList()
        return runCatching { session.core { instance.inviteLinks(roomId) } }.onFailure(session::fail)
            .getOrDefault(emptyList())
    }

    /** Revokes an invite link: whoever opens it afterwards reads that it no longer works. */
    suspend fun revokeInvite(roomId: String, inviteId: String) {
        val instance = session.client ?: return
        runCatching { session.core { instance.revokeInvite(roomId, inviteId) } }.onFailure(session::fail)
    }

    /** The 60 digits both sides compare to check a member's device. */
    suspend fun safetyNumber(deviceId: String): String? {
        val instance = session.client ?: return null
        return runCatching { session.core { instance.safetyNumber(deviceId) } }.onFailure(session::fail).getOrNull()
    }

    /** Marks a member checked, or not; the person's other devices take the mark. */
    suspend fun verify(deviceId: String, verified: Boolean) {
        val instance = session.client ?: return
        runCatching { session.core { instance.setVerified(deviceId, verified) } }.onFailure(session::fail)
        session.refreshRooms()
    }

    private suspend fun sent(call: suspend (BuccanetClient) -> ChatMessage) {
        val instance = session.client ?: return
        runCatching { session.core { call(instance) } }.onSuccess { conversations.sent(it) }.onFailure(session::fail)
    }

    private suspend fun changed(call: suspend (BuccanetClient) -> ChatMessage) {
        val instance = session.client ?: return
        runCatching { session.core { call(instance) } }.onSuccess { conversations.changed(it) }.onFailure(session::fail)
    }

    private suspend fun room(call: suspend (BuccanetClient) -> RoomInfo) {
        val instance = session.client ?: return
        runCatching { session.core { call(instance) } }.onFailure(session::fail)
        session.refreshRooms()
    }
}
