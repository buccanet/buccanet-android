package chat.buccanet.android.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import chat.buccanet.android.R
import chat.buccanet.android.ui.conversation.firstName
import chat.buccanet.android.ui.conversation.parseMarkup
import chat.buccanet.android.ui.conversation.systemWords
import uniffi.buccanet_ffi.AttachmentKind
import uniffi.buccanet_ffi.ChatMessage
import chat.buccanet.android.ui.theme.presetCase
import uniffi.buccanet_ffi.RoomInfo

/** A preview on one line: the line breaks of a message or a draft read as spaces. */
private fun oneLine(text: String) = text.replace(Regex("\\s+"), " ").trim()

/** What a message reads as in a preview: what happened, a deletion, or its text without its markers. */
@Composable
fun previewText(message: ChatMessage): String {
    val event = message.system
    val words = parseMarkup(message.text).visible
    return when {
        event != null -> systemWords(event)
        message.deleted -> stringResource(R.string.message_deleted)
        message.poll != null -> stringResource(R.string.preview_poll, message.poll?.question.orEmpty())
        message.event != null -> stringResource(R.string.preview_event, message.event?.info?.title.orEmpty())
        words.isBlank() && message.attachments.isNotEmpty() -> attachmentWord(message.attachments.first().kind)
        else -> words
    }
}

/** A word for an attachment sent without a caption. */
@Composable
private fun attachmentWord(kind: AttachmentKind): String = stringResource(
    when (kind) {
        AttachmentKind.IMAGE -> R.string.attachment_photo
        AttachmentKind.VIDEO -> R.string.attachment_video
        AttachmentKind.VOICE -> R.string.preview_voice
        AttachmentKind.AUDIO, AttachmentKind.FILE -> R.string.message_attachment
    },
)

/**
 * The second line of a room row. A locked room says Locked and nothing more. A draft the person left shows first, marked Draft so it never reads as sent. Then the
 * newest message: "You: " before the person's own, the author's first name before another member's in a group, the
 * text alone in a direct chat. A room without messages counts its members.
 */
@Composable
fun RoomPreview(room: RoomInfo, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val last = room.lastMessage
    val draft = room.draft?.takeIf { it.isNotBlank() }
    val prefix = when {
        room.locked -> null
        draft != null -> presetCase(stringResource(R.string.rooms_draft_prefix))
        last == null || last.system != null -> null
        last.own -> stringResource(R.string.rooms_you_prefix)
        room.peer == null -> stringResource(R.string.rooms_author_prefix, firstName(last.authorName))
        else -> null
    }
    val body = when {
        room.locked -> stringResource(R.string.room_locked_preview)
        draft != null -> oneLine(draft)
        last != null -> oneLine(previewText(last))
        else -> pluralStringResource(R.plurals.rooms_members, room.members.size, room.members.size)
    }
    val text = buildAnnotatedString {
        val marked = SpanStyle(color = if (draft != null) colors.error else colors.onSurface)
        prefix?.let { withStyle(marked) { append(it) } }
        append(body)
    }
    Text(
        text,
        modifier.testTag(if (draft != null) "room-draft" else "room-preview"),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        style = MaterialTheme.typography.bodyMedium,
        color = colors.onSurfaceVariant,
    )
}
