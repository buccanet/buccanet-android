package chat.buccanet.android

import androidx.annotation.StringRes
import kotlinx.coroutines.flow.update
import uniffi.buccanet_ffi.BuccanetException
import uniffi.buccanet_ffi.Contact
import uniffi.buccanet_ffi.DeviceInfo
import uniffi.buccanet_ffi.Handle
import uniffi.buccanet_ffi.Invitation
import uniffi.buccanet_ffi.PendingJoin
import uniffi.buccanet_ffi.Report
import uniffi.buccanet_ffi.RoomInfo

/** The codes an invitation fails with when its room is gone or its link no longer opens it. */
private val CLOSED_INVITATION = setOf(INVITE_EXPIRED, NOT_FOUND)

/** What the person reads when an invitation turned out closed: a direct chat no longer exists, a room no longer opens. */
@StringRes
private fun Invitation.goneWords(): Int =
    if (direct) R.string.invitations_gone_direct else R.string.invitations_gone_room

/** The person behind this device: its contacts, the invitations waiting for it, and its devices. */
class People internal constructor(private val session: Session) {
    private val state get() = session.mutable

    suspend fun refresh() {
        val instance = session.client ?: return
        val contacts = session.core { instance.contacts() }
        val blocked = session.core { instance.blocked() }
        val invitations = session.core { instance.invitations() }
        val devices = session.core { instance.devices() }
        state.update { it.copy(contacts = contacts, blocked = blocked, invitations = invitations, devices = devices) }
    }

    suspend fun refreshBlocked() {
        val instance = session.client ?: return
        val blocked = session.core { instance.blocked() }
        state.update { it.copy(blocked = blocked) }
    }

    suspend fun refreshDevices() {
        val instance = session.client ?: return
        val devices = session.core { instance.devices() }
        state.update { it.copy(devices = devices) }
    }

    suspend fun refreshInvitations() {
        val instance = session.client ?: return
        val invitations = session.core { instance.invitations() }
        state.update { it.copy(invitations = invitations) }
    }

    /** A device joining this person leaves the waiting list; the rooms it brings show. */
    suspend fun devicesChanged(devices: List<DeviceInfo>) {
        state.update { it.copy(devices = devices, pending = it.pending.filter { p -> p.code == null }) }
        session.refreshRooms()
    }

    suspend fun addContact(personId: String) {
        val instance = session.client ?: return
        val contacts = session.core { instance.addContact(personId) }
        state.update { it.copy(contacts = contacts) }
    }

    /**
     * Adds the person a contact link names; the whole link goes to the core, the card is in its
     * fragment. Returns the new contact, or null when the person was one already.
     */
    suspend fun addContactLink(link: String): Contact? {
        val instance = session.client ?: return null
        return adopt { session.core { instance.addContactLink(link) } }
    }

    /**
     * Adds the person who left a card under a friend name such as `@funnyMonkey`, typed in any
     * case, with or without `@`. Returns the new contact, or null when the person was one already.
     */
    suspend fun claimHandle(name: String): Contact? {
        val instance = session.client ?: return null
        return adopt { session.core { instance.claimHandle(name) } }
    }

    /** Leaves this person's card on the relay under a one time friend name, for its first claim within 10 minutes. */
    suspend fun createHandle(): Handle? {
        val instance = session.client ?: return null
        return session.core { instance.createHandle() }
    }

    /**
     * Takes the contacts a call returns and names the person it added. The list is read before the
     * call, since the core's contactsUpdated event may reach the state before the call returns.
     */
    private suspend fun adopt(call: suspend () -> List<Contact>): Contact? {
        val before = state.value.contacts.map { it.personId }.toSet()
        val contacts = call()
        state.update { it.copy(contacts = contacts) }
        return contacts.firstOrNull { it.personId !in before }
    }

    /** Blocks a person: it leaves the contacts until unblocked, and its invitations are deleted on arrival. */
    suspend fun block(personId: String) {
        val instance = session.client ?: return
        val contacts = session.core { instance.block(personId) }
        state.update { it.copy(contacts = contacts) }
        refreshBlocked()
    }

    /** Reports a person to the relay's operator; returns the report's id. Blocking stays the caller's choice. */
    suspend fun report(report: Report): String {
        val instance = session.client ?: error("this phone has no device")
        return session.core { instance.report(report) }
    }

    /** Lifts a block on every device of the person; a person that was a contact is one again. */
    suspend fun unblock(personId: String) {
        val instance = session.client ?: return
        val contacts = session.core { instance.unblock(personId) }
        state.update { it.copy(contacts = contacts) }
        refreshBlocked()
    }

    /** Invites contacts into a room; each invitation waits in the person's sealed mailbox. */
    suspend fun inviteContacts(roomId: String, personIds: List<String>) {
        val instance = session.client ?: return
        session.core { instance.inviteContacts(roomId, personIds) }
    }

    suspend fun removeContact(personId: String) {
        val instance = session.client ?: return
        val contacts = session.core { instance.removeContact(personId) }
        state.update { it.copy(contacts = contacts) }
    }

    suspend fun contactLink(): String {
        val instance = session.client ?: return ""
        return session.core { instance.contactLink() }
    }

    /** Sends a contact of the person into a room as a card: the person id, name and kind, nothing more. */
    suspend fun shareContact(roomId: String, personId: String) {
        val instance = session.client ?: return
        runCatching { session.core { instance.queueContact(roomId, personId) } }
            .onSuccess { session.conversations.sent(it) }
            .onFailure(session::fail)
    }

    /** Adds the person a contact card shared; the contacts follow. */
    suspend fun addShared(roomId: String, messageId: String) {
        val instance = session.client ?: return
        runCatching { session.core { instance.addSharedContact(roomId, messageId) } }
            .onSuccess { contacts -> state.update { it.copy(contacts = contacts) } }
            .onFailure(session::fail)
    }

    /** The direct chat with a person: the one this device has, or a new one whose invitation waits in their mailbox. */
    suspend fun openDirect(personId: String): RoomInfo? {
        val instance = session.client ?: return null
        val room = session.core { instance.openDirect(personId) }
        session.refreshRooms()
        return room
    }

    /**
     * Asks to join the invitation's room. An invitation whose room was given up or whose link was revoked can never
     * open: the core clears it, and the person reads why it went from the list. Any other failure, as with no
     * network, leaves it in the core and in the list, to accept again.
     */
    suspend fun accept(invitation: Invitation) {
        val instance = session.client ?: return
        try {
            session.core { instance.acceptInvitation(invitation.letterId) }
        } catch (error: BuccanetException.Failed) {
            if (error.code !in CLOSED_INVITATION) {
                refreshInvitations()
                throw error
            }
            dropInvitation(invitation)
            session.notify(invitation.goneWords(), invitation.name)
            return
        }
        dropInvitation(invitation)
        session.notify(R.string.app_asked_to_join, invitation.name)
    }

    suspend fun decline(invitation: Invitation) {
        val instance = session.client ?: return
        session.core { instance.declineInvitation(invitation.letterId) }
        dropInvitation(invitation)
    }

    private fun dropInvitation(invitation: Invitation) =
        state.update { it.copy(invitations = it.invitations.filterNot { i -> i.letterId == invitation.letterId }) }

    /** A link that adds a new device to this person. */
    suspend fun linkDevice(): String {
        val instance = session.client ?: return ""
        return session.core { instance.linkDevice() }
    }

    /** Asks to join a person's devices from a link; returns the code this screen shows. */
    suspend fun joinAsDevice(link: String): String {
        val instance = session.client ?: return ""
        return session.core { instance.joinAsDevice(link) }
    }

    /** Lets in a device waiting in the person's devices room, once its code matched. */
    suspend fun letIn(request: PendingJoin) = session.decide(request, approve = true)

    suspend fun unlink(device: DeviceInfo) {
        val instance = session.client ?: return
        session.core { instance.unlinkDevice(device.deviceId) }
        val devices = session.core { instance.devices() }
        state.update { it.copy(devices = devices) }
        session.refreshRooms()
    }
}
