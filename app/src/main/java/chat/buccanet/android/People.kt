package chat.buccanet.android

import kotlinx.coroutines.flow.update
import uniffi.buccanet_ffi.DeviceInfo
import uniffi.buccanet_ffi.Invitation
import uniffi.buccanet_ffi.PendingJoin
import uniffi.buccanet_ffi.RoomInfo

/** The person behind this device: its contacts, the invitations waiting for it, and its devices. */
class People internal constructor(private val session: Session) {
    private val state get() = session.mutable

    suspend fun refresh() {
        val instance = session.client ?: return
        val contacts = session.core { instance.contacts() }
        val invitations = session.core { instance.invitations() }
        val devices = session.core { instance.devices() }
        state.update { it.copy(contacts = contacts, invitations = invitations, devices = devices) }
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

    /** Adds the person a contact link names; the whole link goes to the core, the card is in its fragment. */
    suspend fun addContactLink(link: String) {
        val instance = session.client ?: return
        val contacts = session.core { instance.addContactLink(link) }
        state.update { it.copy(contacts = contacts) }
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

    /** The direct chat with a person: the one this device has, or a new one whose invitation waits in their mailbox. */
    suspend fun openDirect(personId: String): RoomInfo? {
        val instance = session.client ?: return null
        val room = session.core { instance.openDirect(personId) }
        session.refreshRooms()
        return room
    }

    suspend fun accept(invitation: Invitation) {
        val instance = session.client ?: return
        session.core { instance.acceptInvitation(invitation.letterId) }
        dropInvitation(invitation)
        session.notify("Asked to join. The chat opens once ${invitation.name} lets you in.")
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
