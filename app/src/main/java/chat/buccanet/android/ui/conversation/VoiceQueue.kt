package chat.buccanet.android.ui.conversation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import chat.buccanet.android.Session
import chat.buccanet.android.Timeline
import chat.buccanet.android.media.VoiceItem
import chat.buccanet.android.ui.voice.nextVoice

/**
 * Lets voice messages play one after the other: while one of this room plays, the next voice message of the room is
 * read into a file ahead of time and handed to the player, which starts it when the current one ends.
 */
@Composable
fun QueueNextVoice(session: Session, timeline: Timeline?) {
    val playback by session.voice.playback.collectAsState()
    val playing = playback?.takeIf { it.roomId == timeline?.roomId } ?: return
    val messages = timeline?.items.orEmpty()
    LaunchedEffect(playing.attachmentId, messages.size) {
        val current = messages.firstOrNull { it.id == playing.messageId } ?: return@LaunchedEffect
        val file =
            session.media.file(current.attachments.first { it.id == playing.attachmentId }) ?: return@LaunchedEffect
        val now = VoiceItem(playing.roomId, playing.messageId, playing.attachmentId, file)
        val (message, attachment) = nextVoice(messages, now) ?: return@LaunchedEffect
        val nextFile = session.media.file(attachment) ?: return@LaunchedEffect
        val next = VoiceItem(message.roomId, message.id, attachment.id, nextFile)
        session.voice.nextAfter = { ended -> next.takeIf { ended.attachmentId == playing.attachmentId } }
    }
}
