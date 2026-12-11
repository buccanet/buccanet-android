package chat.buccanet.android.ui.voice

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.media.Playback
import chat.buccanet.android.media.VoiceItem
import chat.buccanet.android.media.VoicePlayer
import chat.buccanet.android.ui.theme.Spacing
import java.io.File
import uniffi.buccanet_ffi.AttachmentView
import uniffi.buccanet_ffi.ChatMessage

/** The width of a voice bubble's waveform and its height. */
private val WaveWidth = 168.dp
private val WaveHeight = 32.dp

/** How close the player must come to an asked position before the bubble stops showing the asked one. */
private const val SEEK_SETTLED_MS = 300L

/** The speed as its chip writes it: 1×, 1.5×, 2×. */
fun speedWords(speed: Float): String = if (speed % 1f == 0f) "${speed.toInt()}×" else "$speed×"

/**
 * A voice message: play or pause, its waveform filling in [ink] as the app's player moves through it, its length
 * before any byte arrives and its position while it plays, and the speed while it plays. A tap or a drag on the
 * waveform moves to that point, shown at once. A spinner stands in for play until the phone holds the recording.
 */
@Composable
fun VoiceBubble(
    attachment: AttachmentView,
    message: ChatMessage,
    player: VoicePlayer,
    fileOf: suspend (AttachmentView) -> File?,
    ink: Color,
    muted: Color,
    modifier: Modifier = Modifier,
) {
    val playback by player.playback.collectAsState()
    val mine = playback?.takeIf { it.attachmentId == attachment.id }
    var file by remember(attachment.id) { mutableStateOf<File?>(null) }
    LaunchedEffect(attachment.id, attachment.state, attachment.done) { if (file == null) file = fileOf(attachment) }
    var asked by remember(attachment.id) { mutableStateOf<Long?>(null) }
    LaunchedEffect(mine?.positionMs, asked) {
        val wanted = asked ?: return@LaunchedEffect
        if (mine != null && kotlin.math.abs(mine.positionMs - wanted) < SEEK_SETTLED_MS) asked = null
    }
    val duration = attachment.durationMs?.toLong()?.takeIf { it > 0 } ?: mine?.durationMs ?: 0L
    val position = asked ?: mine?.positionMs ?: 0L
    val start = { at: Long? ->
        val held = file
        if (held != null) {
            if (mine == null) player.play(VoiceItem(message.roomId, message.id, attachment.id, held))
            at?.let {
                asked = it
                player.seek(it)
            }
        }
    }
    Row(
        modifier.testTag("voice-bubble"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.S),
    ) {
        PlayButton(ready = file != null, playing = mine?.playing == true, ink) {
            if (mine != null) player.toggle() else start(null)
        }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.XXS)) {
            val progress = if (duration > 0) position.toFloat() / duration else 0f
            Seekable(duration, onSeek = { start(it) }) {
                WaveformBars(
                    levelsOf(attachment.waveform),
                    progress,
                    ink,
                    muted,
                    Modifier.width(WaveWidth).height(WaveHeight),
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.S),
            ) {
                TimeText(
                    if (mine != null || asked != null) position else duration,
                    muted,
                    Modifier.testTag("voice-duration"),
                )
                if (mine != null) SpeedChip(mine, ink, player::cycleSpeed)
            }
        }
    }
}

@Composable
private fun PlayButton(ready: Boolean, playing: Boolean, ink: Color, onClick: () -> Unit) {
    if (!ready) {
        Box(Modifier.size(48.dp).testTag("voice-loading"), contentAlignment = Alignment.Center) {
            val loading = stringResource(R.string.voice_loading)
            CircularProgressIndicator(
                Modifier.size(24.dp).semantics { contentDescription = loading },
                color = ink,
                strokeWidth = 2.dp,
            )
        }
        return
    }
    IconButton(onClick = onClick, modifier = Modifier.testTag("voice-play")) {
        val label = stringResource(if (playing) R.string.voice_pause_play else R.string.voice_play)
        Icon(painterResource(if (playing) R.drawable.ic_pause else R.drawable.ic_play), label, tint = ink)
    }
}

/** A tap or a horizontal drag on the waveform names a position in the message. */
@Composable
private fun Seekable(duration: Long, onSeek: (Long) -> Unit, content: @Composable () -> Unit) {
    if (duration <= 0) {
        content()
        return
    }
    val at = { x: Float, width: Int -> ((x / width).coerceIn(0f, 1f) * duration).toLong() }
    Box(
        Modifier.testTag("voice-wave")
            .pointerInput(duration) { detectTapGestures { onSeek(at(it.x, size.width)) } }
            .pointerInput(duration) {
                detectHorizontalDragGestures { change, _ -> onSeek(at(change.position.x, size.width)) }
            },
    ) { content() }
}

/** The speed of the message playing; a tap moves to the next one. */
@Composable
private fun SpeedChip(playback: Playback, ink: Color, onClick: () -> Unit) {
    val label = stringResource(R.string.voice_speed, speedWords(playback.speed))
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = ink.copy(alpha = 0.14f),
        modifier = Modifier.semantics { contentDescription = label }.testTag("voice-speed"),
    ) {
        Text(
            speedWords(playback.speed),
            Modifier.padding(horizontal = Spacing.S, vertical = Spacing.XXS),
            style = MaterialTheme.typography.labelMedium.merge(TabularDigits),
            color = ink,
        )
    }
}
