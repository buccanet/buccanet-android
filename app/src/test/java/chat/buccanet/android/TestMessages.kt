package chat.buccanet.android

import uniffi.buccanet_ffi.ChatMessage
import uniffi.buccanet_ffi.Delivery
import uniffi.buccanet_ffi.DeviceKind

/** A plain text message of room `r` for tests: from Ada, or from the person when [own]. */
fun chatMessage(id: String, seq: ULong, own: Boolean = false, delivery: Delivery? = null, text: String = id) =
    ChatMessage(
        roomId = "r",
        id = id,
        seq = seq,
        senderDeviceId = if (own) "me" else "ada",
        authorName = if (own) "Me" else "Ada",
        authorKind = DeviceKind.HUMAN,
        text = text,
        at = "2026-12-11T10:00:00Z",
        own = own,
        shared = false,
        mentions = emptyList(),
        unreadable = false,
        delivery = delivery,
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
        linkPreview = null,
        unsupported = false,
    )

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
    lastActivityMs = 0u,
    lastMessage = null,
    draft = null,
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
