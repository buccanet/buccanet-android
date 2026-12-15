package chat.buccanet.android.ui

import androidx.annotation.DrawableRes
import java.text.BreakIterator
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import chat.buccanet.android.R
import chat.buccanet.android.ui.conversation.firstName
import chat.buccanet.android.ui.conversation.parseMarkup
import chat.buccanet.android.ui.conversation.systemWords
import uniffi.buccanet_ffi.AttachmentKind
import uniffi.buccanet_ffi.ChatMessage
import chat.buccanet.android.ui.theme.presetCase
import uniffi.buccanet_ffi.RoomInfo

/** The characters a preview keeps, about a row's width on a wide phone. */
const val PREVIEW_CHARS = 100

/**
 * A preview of a message or a draft: its first line that holds words, spaces folded, and at most [max] characters,
 * cut between two characters as a person sees them, never inside an emoji. An ellipsis says more follows. The row
 * and what a screen reader says carry this alone, never a whole text of thousands of characters.
 */
fun shortPreview(text: String, max: Int = PREVIEW_CHARS): String {
    val lines = text.trim().lines()
    val first = lines.first().replace(Regex("\\s+"), " ").trim()
    val characters = BreakIterator.getCharacterInstance().apply { setText(first) }
    var end = 0
    repeat(max) {
        val next = characters.following(end)
        if (next == BreakIterator.DONE) return@repeat
        end = next
    }
    val cut = end < first.length || lines.drop(1).any { it.isNotBlank() }
    return if (cut) first.substring(0, end).trimEnd() + "…" else first
}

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

/** The mark of a message that carries attachments, shown before its preview: a microphone, a photo, a video, a file. */
@DrawableRes
fun previewMark(message: ChatMessage): Int? {
    if (message.system != null || message.deleted || message.poll != null || message.event != null) return null
    return when (message.attachments.firstOrNull()?.kind) {
        AttachmentKind.IMAGE -> R.drawable.ic_image
        AttachmentKind.VIDEO -> R.drawable.ic_video
        AttachmentKind.VOICE -> R.drawable.ic_mic
        AttachmentKind.AUDIO, AttachmentKind.FILE -> R.drawable.ic_document
        null -> null
    }
}

/** The key of the kind mark inside the preview's text. */
private const val MARK = "mark"

/**
 * The second line of a room row. A locked room says Locked and nothing more. A draft the person left shows first,
 * marked Draft so it never reads as sent. Then the newest message: "You: " before the person's own, the author's
 * first name before another member's in a group, the text alone in a direct chat, with the mark of what it carries;
 * what happened to the room reads in italics. A group without messages counts its members; a direct chat without
 * messages waits for the other person to join, or has no message yet.
 */
@Composable
fun RoomPreview(room: RoomInfo, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val draft = room.draft?.takeIf { it.isNotBlank() }
    val last = room.lastMessage.takeIf { !room.locked && draft == null }
    val body = when {
        room.locked -> stringResource(R.string.room_locked_preview)
        draft != null -> shortPreview(draft)
        last != null -> shortPreview(previewText(last))
        room.peer != null -> emptyChat(room)
        else -> pluralStringResource(R.plurals.rooms_members, room.members.size, room.members.size)
    }
    val mark = last?.let(::previewMark)
    val text = buildAnnotatedString {
        val marked = SpanStyle(color = if (draft != null) colors.error else colors.onSurface)
        previewPrefix(room, draft, last)?.let { withStyle(marked) { append(it) } }
        if (mark != null) appendInlineContent(MARK, " ")
        append(body)
    }
    val inline = mark?.let { mapOf(MARK to markContent(it, colors.onSurfaceVariant)) }.orEmpty()
    Text(
        text,
        modifier.testTag(if (draft != null) "room-draft" else "room-preview"),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        style = MaterialTheme.typography.bodyMedium,
        color = colors.onSurfaceVariant,
        fontStyle = if (last?.system != null) FontStyle.Italic else null,
        inlineContent = inline,
    )
}

/** A direct chat with no message: the other person has not joined yet, or nobody wrote. */
@Composable
private fun emptyChat(room: RoomInfo): String {
    val other = room.members.firstOrNull { !it.own }
    if (other != null) return stringResource(R.string.conversation_empty_title)
    val name = room.displayName() ?: stringResource(R.string.rooms_untitled)
    return stringResource(R.string.chat_waiting, name)
}

/** What goes before the preview: Draft, You, or the author's first name in a group. */
@Composable
private fun previewPrefix(room: RoomInfo, draft: String?, last: ChatMessage?): String? = when {
    room.locked -> null
    draft != null -> presetCase(stringResource(R.string.rooms_draft_prefix))
    last == null || last.system != null -> null
    last.own -> stringResource(R.string.rooms_you_prefix)
    room.peer == null -> stringResource(R.string.rooms_author_prefix, firstName(last.authorName))
    else -> null
}

/** The kind mark as text content: an icon the size of a letter with a little room after it. */
private fun markContent(@DrawableRes icon: Int, tint: Color) = InlineTextContent(
    Placeholder(1.25.em, 1.em, PlaceholderVerticalAlign.TextCenter),
) {
    Icon(painterResource(icon), null, Modifier.padding(end = 2.dp), tint = tint)
}
