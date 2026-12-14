package chat.buccanet.android.ui.voice

import androidx.compose.runtime.collectAsState
import chat.buccanet.android.ui.theme.SendArrow
import chat.buccanet.android.Session
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import chat.buccanet.android.media.VoiceDrafts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import chat.buccanet.android.R
import chat.buccanet.android.media.VoiceTake
import chat.buccanet.android.ui.theme.Buccanet
import chat.buccanet.android.ui.theme.Spacing
import kotlinx.coroutines.delay

/** How far left the finger goes to throw the recording away, and how far up to lock it. */
private val CancelReach = 120.dp
private val LockReach = 80.dp

/** The size of the microphone button, the 48 dp touch target. */
private val ButtonSize = 48.dp

/** How long the note on a refused microphone stays. */
private const val NOTICE_MS = 5_000L

/**
 * The voice recording of one room, which outlives a recomposition and follows the room's composer. A take left unsent
 * when the room closes is kept as the room's draft and waits in its preview the next time the room opens.
 */
@Composable
fun rememberVoiceComposing(roomId: String, drafts: VoiceDrafts): VoiceComposing {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val voice = remember(roomId) {
        VoiceComposing(context.applicationContext, scope).apply {
            onSettled = { drafts.clear(roomId) }
            drafts.load(roomId)?.let(::restore)
        }
    }
    DisposableEffect(voice) {
        onDispose { voice.leave()?.let { drafts.save(roomId, it) } }
    }
    return voice
}

/** Tells the room while the person records, held or locked, and that it stopped when the room closes. */
@Composable
fun TellRecording(session: Session, roomId: String, voice: VoiceComposing) {
    val recording = voice.phase == VoicePhase.HOLDING || voice.phase == VoicePhase.LOCKED
    LaunchedEffect(roomId, recording) { session.conversations.recording(roomId, recording) }
    DisposableEffect(roomId) {
        onDispose { session.launch { session.conversations.recording(roomId, false) } }
    }
}

/**
 * The microphone, at the composer's end while its field is empty. A press starts recording at once and the finger
 * then decides: up past the lock locks with a tick, left past the cancel reach throws the recording away, and letting
 * go sends it unless it is locked. While a recording is locked or waits in its preview, the button sends it. The first
 * press asks for the microphone and records nothing until it is allowed.
 */
@Composable
fun MicButton(voice: VoiceComposing, onSend: (VoiceTake) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val send by rememberUpdatedState(onSend)
    val asking = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        voice.refused = !granted
    }
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val reach = with(density) { Reach(CancelReach.toPx(), LockReach.toPx()) }
    val hands = voice.phase == VoicePhase.LOCKED || voice.phase == VoicePhase.PREVIEW
    val label = stringResource(if (hands) R.string.voice_send else R.string.voice_record)
    Box(modifier.size(ButtonSize), contentAlignment = Alignment.Center) {
        if (voice.phase == VoicePhase.HOLDING) LockHint(voice, reach.lock)
        val press = Modifier.pointerInput(hands) {
            if (hands) {
                awaitEachGesture {
                    awaitFirstDown()
                    if (waitForUpOrCancellation() != null) voice.finish(send)
                }
                return@pointerInput
            }
            holdToRecord(voice, reach, haptics, start = {
                val allowed = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                    PackageManager.PERMISSION_GRANTED
                if (!allowed) asking.launch(Manifest.permission.RECORD_AUDIO)
                allowed && voice.begin()
            }, onSend = { send(it) })
        }
        Surface(
            shape = CircleShape,
            color = Buccanet.accents.action,
            contentColor = Buccanet.accents.onAction,
            modifier = Modifier.size(ButtonSize).then(press)
                .semantics {
                    contentDescription = label
                    role = Role.Button
                }.testTag("mic"),
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (hands) SendArrow(null) else Icon(painterResource(R.drawable.ic_mic), null)
            }
        }
    }
}

/** The distances, in pixels, past which a slide cancels or locks. */
private class Reach(val cancel: Float, val lock: Float)

/** One gesture from press to release, as a state machine: holding, then locked, cancelled or sent. */
private suspend fun PointerInputScope.holdToRecord(
    voice: VoiceComposing,
    reach: Reach,
    haptics: HapticFeedback,
    start: () -> Boolean,
    onSend: (VoiceTake) -> Unit,
) = awaitEachGesture {
    val down = awaitFirstDown()
    if (!start()) return@awaitEachGesture
    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    while (voice.phase == VoicePhase.HOLDING) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
        change.consume()
        if (!change.pressed) {
            voice.release(onSend)
            break
        }
        voice.dragX = (change.position.x - down.position.x).coerceAtMost(0f)
        voice.dragY = (change.position.y - down.position.y).coerceAtMost(0f)
        when {
            -voice.dragY > reach.lock -> {
                haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                voice.lock()
            }

            -voice.dragX > reach.cancel -> voice.cancel()
        }
    }
}

/** The lock above the button while the finger holds it, filling as the finger slides up toward it. */
@Composable
private fun LockHint(voice: VoiceComposing, lockAt: Float) {
    val filled = (-voice.dragY / lockAt).coerceIn(0f, 1f)
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier.offset(y = -(ButtonSize + Spacing.XL)).size(40.dp)
            .background(colors.surfaceContainerHigh, CircleShape).testTag("voice-lock-hint"),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(R.drawable.ic_lock),
            stringResource(R.string.voice_lock_hint),
            Modifier.graphicsLayer {
                alpha = 0.4f + 0.6f * filled
                scaleX = 1f + 0.2f * filled
                scaleY = scaleX
            },
            tint = if (filled >= 1f) colors.primary else colors.onSurfaceVariant,
        )
    }
}

/**
 * The word on a refused microphone, or on a press too short to record, above the composer for a few seconds; and while
 * another app holds the audio, why the recording paused.
 */
@Composable
fun VoiceNotice(voice: VoiceComposing, modifier: Modifier = Modifier) {
    val interrupted by voice.recorder.interrupted.collectAsState()
    if (interrupted) {
        Text(
            stringResource(R.string.voice_interrupted),
            modifier.padding(horizontal = Spacing.L, vertical = Spacing.XS).testTag("voice-interrupted"),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    if (!voice.refused && !voice.tooShort) return
    LaunchedEffect(voice.refused, voice.tooShort) {
        delay(NOTICE_MS)
        voice.refused = false
        voice.tooShort = false
    }
    Text(
        stringResource(if (voice.refused) R.string.voice_permission_refused else R.string.voice_hold),
        modifier.padding(horizontal = Spacing.L, vertical = Spacing.XS).testTag("voice-permission"),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
    )
}
