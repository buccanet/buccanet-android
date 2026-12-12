package chat.buccanet.android.ui.conversation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import chat.buccanet.android.media.VoicePlayer
import chat.buccanet.android.ui.gatherings.EventActions
import chat.buccanet.android.ui.gatherings.EventBubble
import chat.buccanet.android.ui.gatherings.PollActions
import chat.buccanet.android.ui.gatherings.PollBubble
import chat.buccanet.android.ui.voice.VoiceBubble
import uniffi.buccanet_ffi.AttachmentKind
import uniffi.buccanet_ffi.ChatMessage

/** The app's voice player, for the voice bubbles of the open room. */
val LocalVoicePlayer = staticCompositionLocalOf<VoicePlayer?> { null }

/**
 * What a bubble carries besides its text and pictures: voice messages, a poll, an event or a contact card. The author
 * of a poll may close it, and the author of an event may edit or cancel it.
 */
@Composable
fun MessageExtras(message: ChatMessage, ink: BubbleInk, handlers: MessageHandlers) {
    val player = LocalVoicePlayer.current
    val media = LocalMediaFiles.current
    message.attachments.filter { it.kind == AttachmentKind.VOICE }.forEach { voice ->
        if (player != null && media != null) VoiceBubble(voice, message, player, { media.file(it) }, ink.text, ink.meta)
    }
    message.poll?.let { poll ->
        val actions = PollActions(
            onVote = { handlers.onVote(message, it) },
            onDetails = { handlers.onPollDetails(message) },
            onClose = if (message.own) ({ handlers.onClosePoll(message) }) else null,
        )
        PollBubble(poll, ink.text, ink.accent, actions)
    }
    message.event?.let { event ->
        val actions = EventActions(
            onAnswer = { handlers.onRsvp(message, it) },
            onEdit = if (message.own) ({ handlers.onEditEvent(message) }) else null,
            onCancel = if (message.own) ({ handlers.onCancelEvent(message) }) else null,
        )
        EventBubble(event, ink.text, ink.accent, actions)
    }
    SharedContactCard(message, ink, handlers)
}
