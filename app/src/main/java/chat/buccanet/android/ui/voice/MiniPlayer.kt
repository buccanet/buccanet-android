package chat.buccanet.android.ui.voice

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import chat.buccanet.android.R
import chat.buccanet.android.media.VoiceItem
import chat.buccanet.android.media.VoicePlayer
import chat.buccanet.android.ui.theme.Spacing
import uniffi.buccanet_ffi.AttachmentKind
import uniffi.buccanet_ffi.AttachmentView
import uniffi.buccanet_ffi.ChatMessage

/**
 * The voice message playing or paused, as a compact bar where the person is: which room, play or pause, how far it
 * got, the speed and close. A tap on the bar opens the room at the message. It shows nothing while no message plays.
 * The app's one player is its only source, so the bar and the bubbles always agree.
 */
@Composable
fun MiniPlayer(
    player: VoicePlayer,
    title: (roomId: String) -> String,
    onOpen: (roomId: String, messageId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val playback by player.playback.collectAsState()
    val now = playback ?: return
    val colors = MaterialTheme.colorScheme
    Surface(modifier.fillMaxWidth().testTag("mini-player"), color = colors.surfaceContainerHigh) {
        Column {
            val progress = if (now.durationMs > 0) now.positionMs.toFloat() / now.durationMs else 0f
            LinearProgressIndicator(progress = { progress.coerceIn(0f, 1f) }, Modifier.fillMaxWidth())
            Row(
                Modifier.fillMaxWidth().clickable { onOpen(now.roomId, now.messageId) }.padding(horizontal = Spacing.S),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.XS),
            ) {
                IconButton(onClick = player::toggle, modifier = Modifier.testTag("mini-player-play")) {
                    val label = stringResource(if (now.playing) R.string.voice_pause_play else R.string.voice_play)
                    Icon(painterResource(if (now.playing) R.drawable.ic_pause else R.drawable.ic_play), label)
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.voice_playing_in, title(now.roomId)),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    TimeText(now.positionMs, colors.onSurfaceVariant)
                }
                val speed = stringResource(R.string.voice_speed, speedWords(now.speed))
                TextButton(
                    onClick = player::cycleSpeed,
                    modifier = Modifier.semantics { contentDescription = speed }.testTag("mini-player-speed"),
                ) { Text(speedWords(now.speed), style = MaterialTheme.typography.labelLarge.merge(TabularDigits)) }
                IconButton(onClick = player::stop, modifier = Modifier.testTag("mini-player-close")) {
                    Icon(painterResource(R.drawable.ic_close), stringResource(R.string.voice_close))
                }
            }
        }
    }
}

/**
 * The voice message to play after [after] in [messages]: the next message in seq order that carries a voice
 * recording, with that recording; null when none follows.
 */
fun nextVoice(messages: List<ChatMessage>, after: VoiceItem): Pair<ChatMessage, AttachmentView>? {
    val ordered = messages.filter { it.seq > 0UL }.sortedBy { it.seq }
    val at = ordered.indexOfFirst { it.id == after.messageId }
    if (at < 0) return null
    return ordered.drop(at + 1).firstNotNullOfOrNull { message ->
        message.attachments.firstOrNull { it.kind == AttachmentKind.VOICE }?.let { message to it }
    }
}
