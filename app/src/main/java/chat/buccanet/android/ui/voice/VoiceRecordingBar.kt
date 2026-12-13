package chat.buccanet.android.ui.voice

import chat.buccanet.android.ui.theme.Motion
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.media.RecorderState
import chat.buccanet.android.ui.theme.Spacing
import kotlin.math.roundToInt

/** The height of the bar, the height of a one line field. */
private val BarHeight = 56.dp
private val WaveHeight = 28.dp
private val DotSize = 10.dp

/**
 * The recording, in place of the composer's field while it is active. Held: a red dot, the timer, the live waveform,
 * and Slide to cancel moving with the finger. Locked: delete, the timer and waveform, pause or resume, and stop into
 * the preview. In the preview: delete, play or pause, and the take's waveform filling as it plays. The microphone
 * button beside the bar sends.
 */
@Composable
fun VoiceRecordingBar(voice: VoiceComposing, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().heightIn(min = BarHeight).background(
            colors.surfaceContainerHigh,
            MaterialTheme.shapes.extraLarge,
        )
            .padding(horizontal = Spacing.S).testTag("voice-bar"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.S),
    ) {
        when (voice.phase) {
            VoicePhase.HOLDING -> Holding(voice)
            VoicePhase.LOCKED -> Locked(voice)
            VoicePhase.PREVIEW -> Preview(voice)
            VoicePhase.IDLE -> Unit
        }
    }
}

@Composable
private fun RowScope.Holding(voice: VoiceComposing) {
    RecordingDot(paused = false)
    Recorded(voice)
    val hint = stringResource(R.string.voice_slide_cancel)
    Text(
        "‹ $hint",
        Modifier.padding(start = Spacing.S).offsetBy(voice.dragX).testTag("voice-slide-cancel"),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
    )
}

@Composable
private fun RowScope.Locked(voice: VoiceComposing) {
    val state by voice.recorder.state.collectAsState()
    val paused = state == RecorderState.PAUSED
    BarAction(R.drawable.ic_delete, R.string.voice_delete, "voice-delete", voice::cancel)
    RecordingDot(paused)
    Recorded(voice)
    val icon = if (paused) R.drawable.ic_mic else R.drawable.ic_pause
    BarAction(icon, if (paused) R.string.voice_resume else R.string.voice_pause, "voice-pause", voice::pauseOrResume)
    BarAction(R.drawable.ic_stop, R.string.voice_stop, "voice-stop", voice::toPreview)
}

@Composable
private fun RowScope.Preview(voice: VoiceComposing) {
    val take = voice.take ?: return
    val player = voice.preview
    BarAction(R.drawable.ic_delete, R.string.voice_delete, "voice-delete", voice::cancel)
    val icon = if (player.playing) R.drawable.ic_pause else R.drawable.ic_play
    BarAction(
        icon,
        if (player.playing) R.string.voice_pause_play else R.string.voice_play,
        "voice-preview-play",
        voice::togglePreview,
    )
    val progress = if (take.durationMs > 0) player.positionMs.toFloat() / take.durationMs else 0f
    val colors = MaterialTheme.colorScheme
    WaveformBars(
        levelsOf(take.waveform),
        progress,
        colors.primary,
        colors.outline,
        Modifier.weight(1f).height(WaveHeight),
    )
    TimeText(
        if (player.playing) player.positionMs else take.durationMs,
        colors.onSurfaceVariant,
        Modifier.testTag("voice-time"),
    )
}

/** The timer and the live waveform of the recording. */
@Composable
private fun RowScope.Recorded(voice: VoiceComposing) {
    val elapsed by voice.recorder.elapsedMs.collectAsState()
    val levels by voice.recorder.levels.collectAsState()
    val colors = MaterialTheme.colorScheme
    TimeText(elapsed, colors.onSurface, Modifier.testTag("voice-timer"))
    WaveformBars(levels, progress = 1f, colors.primary, colors.primary, Modifier.weight(1f).height(WaveHeight))
}

/** The red dot of a recording, breathing while it records and still while it is paused. */
@Composable
private fun RecordingDot(paused: Boolean) {
    val breathing = rememberInfiniteTransition(label = "recording")
    val breath = infiniteRepeatable<Float>(tween(Motion.PULSE_MS), RepeatMode.Reverse)
    val alpha by breathing.animateFloat(1f, 0.3f, breath, label = "dot")
    Box(
        Modifier.size(DotSize).graphicsLayer { this.alpha = if (paused) 1f else alpha }
            .background(MaterialTheme.colorScheme.error, CircleShape).testTag("voice-dot"),
    )
}

@Composable
private fun BarAction(@DrawableRes icon: Int, @StringRes label: Int, tag: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.testTag(tag)) {
        Icon(painterResource(icon), stringResource(label))
    }
}

/** Moves a node sideways with the finger, without changing its place in the layout. */
private fun Modifier.offsetBy(x: Float): Modifier = offset { IntOffset(x.roundToInt(), 0) }
