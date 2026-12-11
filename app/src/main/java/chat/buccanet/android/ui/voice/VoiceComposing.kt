package chat.buccanet.android.ui.voice

import android.content.Context
import android.media.MediaPlayer
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import chat.buccanet.android.media.RecorderState
import chat.buccanet.android.media.VoiceRecorder
import chat.buccanet.android.media.VoiceTake
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Where a voice message stands: none, held under the finger, locked hands free, or waiting in its preview. */
enum class VoicePhase { IDLE, HOLDING, LOCKED, PREVIEW }

/** The shortest press that sends a voice message. */
private const val SHORTEST_MS = 1_000L

/** How often the preview's position is read. */
private const val PREVIEW_TICK_MS = 50L

/**
 * A voice message being recorded in one room. Holding the microphone records; sliding up locks the recording so the
 * finger can leave, sliding left throws it away, and letting go sends it unless it is locked. A locked recording
 * pauses and resumes, and stops into a preview the person hears before sending; hearing it creates no message.
 */
@Stable
class VoiceComposing(context: Context, private val scope: CoroutineScope) {
    val recorder = VoiceRecorder(context)

    var phase by mutableStateOf(VoicePhase.IDLE)
        private set

    /** How far the finger moved from where it pressed, in pixels: left is negative x, up is negative y. */
    var dragX by mutableFloatStateOf(0f)
    var dragY by mutableFloatStateOf(0f)

    /** True once the person refused the microphone, until they try again. */
    var refused by mutableStateOf(false)

    /** The recording that waits in its preview. */
    var take by mutableStateOf<VoiceTake?>(null)
        private set

    val preview = PreviewPlayer(scope)

    /** Runs once the take is sent or thrown away, so the room's kept draft goes with it. */
    var onSettled: () -> Unit = {}

    /** True while the composer shows the recording in place of its field. */
    val active: Boolean get() = phase != VoicePhase.IDLE

    val paused: Boolean get() = recorder.state.value == RecorderState.PAUSED

    /** Starts recording under the finger; false when the microphone could not be opened. */
    fun begin(): Boolean {
        if (phase != VoicePhase.IDLE || !recorder.start()) return false
        refused = false
        dragX = 0f
        dragY = 0f
        phase = VoicePhase.HOLDING
        return true
    }

    fun lock() {
        if (phase == VoicePhase.HOLDING) phase = VoicePhase.LOCKED
    }

    /** True for a moment after a press too short to record anything, to say the button is held. */
    var tooShort by mutableStateOf(false)

    /**
     * The finger left the button: an unlocked recording is sent, a locked one goes on. A press shorter than a second
     * records nothing worth sending, as a tap does, so it is thrown away with a word on holding the button.
     */
    fun release(onSend: (VoiceTake) -> Unit) {
        if (phase != VoicePhase.HOLDING) return
        val take = recorder.stop()
        phase = VoicePhase.IDLE
        if (take == null || take.durationMs < SHORTEST_MS) {
            take?.file?.delete()
            tooShort = true
            onSettled()
            return
        }
        onSend(take)
        onSettled()
    }

    /** Ends the recording and sends it, or sends the take waiting in its preview. */
    fun finish(onSend: (VoiceTake) -> Unit) {
        val done = if (phase == VoicePhase.PREVIEW) take else recorder.stop()
        preview.stop()
        take = null
        phase = VoicePhase.IDLE
        done?.let(onSend)
        onSettled()
    }

    fun pauseOrResume() {
        if (paused) recorder.resume() else recorder.pause()
    }

    /** Ends the recording into its preview, where nothing is sent until the person sends it. */
    fun toPreview() {
        val stopped = recorder.stop()
        take = stopped
        phase = if (stopped != null) VoicePhase.PREVIEW else VoicePhase.IDLE
    }

    /** Throws the recording or its take away. */
    fun cancel() {
        if (phase == VoicePhase.PREVIEW) take?.file?.delete() else recorder.cancel()
        preview.stop()
        take = null
        phase = VoicePhase.IDLE
        onSettled()
    }

    /** Shows a take kept from an earlier visit of the room in its preview. */
    fun restore(kept: VoiceTake) {
        if (phase != VoicePhase.IDLE) return
        take = kept
        phase = VoicePhase.PREVIEW
    }

    /**
     * The room closes: a recording in progress stops into a take, and the take leaves this composer to be kept as the
     * room's draft. Null when nothing was recorded.
     */
    fun leave(): VoiceTake? {
        val kept = when (phase) {
            VoicePhase.IDLE -> null
            VoicePhase.PREVIEW -> take
            VoicePhase.HOLDING, VoicePhase.LOCKED -> recorder.stop()
        }
        preview.stop()
        take = null
        phase = VoicePhase.IDLE
        return kept
    }

    fun togglePreview() {
        val file = take?.file ?: return
        scope.launch { preview.toggle(file) }
    }
}

/**
 * Plays a take before it is sent, apart from the app's voice player, so hearing it neither stops a message playing
 * elsewhere for long nor creates a message.
 */
@Stable
class PreviewPlayer(private val scope: CoroutineScope) {
    private var player: MediaPlayer? = null
    private var ticker: Job? = null

    var playing by mutableStateOf(false)
        private set
    var positionMs by mutableLongStateOf(0L)
        private set

    fun toggle(file: java.io.File) {
        val current = player
        when {
            current == null -> start(file)

            current.isPlaying -> current.pause().also { playing = false }

            else -> current.start().also {
                playing = true
                tick()
            }
        }
    }

    private fun start(file: java.io.File) {
        val made = MediaPlayer().apply {
            setDataSource(file.path)
            setOnCompletionListener { stop() }
            prepare()
            start()
        }
        player = made
        playing = true
        tick()
    }

    private fun tick() {
        ticker?.cancel()
        ticker = scope.launch {
            while (isActive && playing) {
                positionMs = player?.currentPosition?.toLong() ?: 0L
                delay(PREVIEW_TICK_MS)
            }
        }
    }

    fun stop() {
        ticker?.cancel()
        player?.release()
        player = null
        playing = false
        positionMs = 0L
    }
}
