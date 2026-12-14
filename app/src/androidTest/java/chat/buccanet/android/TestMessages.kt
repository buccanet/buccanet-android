package chat.buccanet.android

import androidx.compose.ui.geometry.Rect
import chat.buccanet.android.ui.conversation.MessageHandlers
import uniffi.buccanet_ffi.AttachmentView
import uniffi.buccanet_ffi.ChatMessage
import uniffi.buccanet_ffi.DeviceKind

/** A plain text message of room `room` for tests: from Ada, or from the person when [own]. */
fun testMessage(id: String, seq: ULong, own: Boolean = false, text: String = id) = ChatMessage(
    roomId = "room",
    id = id,
    seq = seq,
    senderDeviceId = if (own) "me" else "ada",
    authorName = if (own) "Pixel" else "Ada",
    authorKind = DeviceKind.HUMAN,
    text = text,
    at = "2026-12-11T10:00:00Z",
    own = own,
    shared = false,
    mentions = emptyList(),
    unreadable = false,
    delivery = null,
    failure = null,
    replyTo = null,
    forwarded = false,
    editedAt = null,
    deleted = false,
    reactions = emptyList(),
    pinned = false,
    starred = false,
    attachments = emptyList(),
    mentionsAll = false,
    poll = null,
    event = null,
    system = null,
    expiresAtMs = null,
    largeEmoji = 0u,
    contact = null,
    linkPreview = null,
    unsupported = false,
)

/** Handlers that do nothing, for tests to override the gestures they watch. */
open class RecordingHandlers : MessageHandlers {
    override fun onPress(message: ChatMessage, bounds: Rect) = Unit
    override fun onDoubleTap(message: ChatMessage) = Unit
    override fun onSwipeReply(message: ChatMessage) = Unit
    override fun onTap(message: ChatMessage) = false
    override fun isSelected(message: ChatMessage) = false
    override fun onRetry(message: ChatMessage) = Unit
    override fun onDiscard(message: ChatMessage) = Unit
    override fun onQuote(message: ChatMessage) = Unit
    override fun onReactions(message: ChatMessage) = Unit
    override fun onMention(deviceId: String) = Unit
    override fun onMedia(message: ChatMessage, attachment: AttachmentView) = Unit
    override fun onCancel(message: ChatMessage, attachment: AttachmentView) = Unit
    override fun onResume(message: ChatMessage, attachment: AttachmentView) = Unit
    override fun onVote(message: ChatMessage, choices: List<Int>) = Unit
    override fun onPollDetails(message: ChatMessage) = Unit
    override fun onClosePoll(message: ChatMessage) = Unit
    override fun onRsvp(message: ChatMessage, answer: uniffi.buccanet_ffi.RsvpAnswer) = Unit
    override fun onEditEvent(message: ChatMessage) = Unit
    override fun onCancelEvent(message: ChatMessage) = Unit
    override fun onAddShared(message: ChatMessage) = Unit
    override fun onMessagePerson(personId: String) = Unit
}

/** A room for tests, read and kept in the main list unless a test says otherwise. */
fun testRoom(id: String) = uniffi.buccanet_ffi.RoomInfo(
    roomId = id,
    title = id,
    policy = uniffi.buccanet_ffi.RoomPolicy(approval = true, maxMembers = 32u, agentBurst = 0u),
    members = emptyList(),
    admin = false,
    lastSeq = 1u,
    rules = null,
    rulesVersion = 0u,
    readSeq = 1u,
    unread = 0u,
    peer = null,
    devices = false,
    notifications = uniffi.buccanet_ffi.NotificationLevel.EVERY,
    notificationsChosen = false,
    stranger = false,
    peerName = null,
    peerLeft = false,
    lastActivityMs = 0u,
    lastMessage = null,
    draft = null,
    draftReply = null,
    pinned = emptyList(),
    pinnedAtMs = null,
    archived = false,
    markedUnread = false,
    locked = false,
    lists = emptyList(),
    description = null,
    photo = null,
    adminsOnly = false,
    disappearingSecs = 0u,
    shareHistory = false,
    mayWrite = true,
    unreadMentions = 0u,
    firstUnreadMention = null,
)
