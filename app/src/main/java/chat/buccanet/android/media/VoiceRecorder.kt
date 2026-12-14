package chat.buccanet.android.media

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uniffi.buccanet_ffi.AttachmentDraft
import uniffi.buccanet_ffi.AttachmentKind
import java.io.File
import kotlin.math.sqrt

/** How often the microphone's level is read, and how many recent levels the live waveform shows. */
private const val SAMPLE_MS = 50L
private const val LIVE_LEVELS = 48

/** The highest value of MediaRecorder.getMaxAmplitude. */
private const val MAX_AMPLITUDE = 32_767f

/** The weight of the newest level against the one before, which keeps the bars from jumping. */
private const val SMOOTHING = 0.6f

/** The bars of a voice message's waveform as the core keeps it. */
const val WAVEFORM_BARS = 64

enum class RecorderState { IDLE, RECORDING, PAUSED }

/** A finished recording: its file, its length without the paused time, its waveform, and its type. */
class VoiceTake(val file: File, val durationMs: Long, val waveform: ByteArray, val mime: String)

/**
 * Brings levels between 0 and 1 to [bars] bytes from 0 to 255, each the loudest level of its stretch, so a short
 * shout still shows. Fewer levels than bars stretch over them; no levels give a flat line.
 */
fun waveform(levels: List<Float>, bars: Int = WAVEFORM_BARS): ByteArray {
    if (levels.isEmpty()) return ByteArray(bars)
    return ByteArray(bars) { bar ->
        val from = bar * levels.size / bars
        val to = maxOf(from + 1, (bar + 1) * levels.size / bars)
        val loudest = levels.subList(from, to.coerceAtMost(levels.size)).max().coerceIn(0f, 1f)
        (loudest * 255).toInt().toByte()
    }
}

/** A microphone level from getMaxAmplitude, between 0 and 1, with quiet sounds lifted so speech reads clearly. */
fun level(amplitude: Int): Float = sqrt((amplitude / MAX_AMPLITUDE).coerceIn(0f, 1f))

/**
 * Records a voice message: Opus in Ogg on Android 10 and later, AAC in MP4 before. The recording pauses and resumes
 * in one file, so the paused time is never in it, and it pauses by itself when another app takes the audio, as a
 * call does. The live levels, the recorded time and the state follow as flows.
 */
class VoiceRecorder(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audio = context.getSystemService(AudioManager::class.java)
    private val mutableState = MutableStateFlow(RecorderState.IDLE)
    private val mutableElapsed = MutableStateFlow(0L)
    private val mutableLevels = MutableStateFlow<List<Float>>(emptyList())
    private val mutableInterrupted = MutableStateFlow(false)

    val state: StateFlow<RecorderState> = mutableState
    val elapsedMs: StateFlow<Long> = mutableElapsed
    val levels: StateFlow<List<Float>> = mutableLevels

    /** True while the recording waits paused because another app took the audio, as a call does. */
    val interrupted: StateFlow<Boolean> = mutableInterrupted

    private var recorder: MediaRecorder? = null
    private var file: File? = null
    private val allLevels = ArrayList<Float>()
    private var recordedMs = 0L
    private var segmentStart = 0L
    private var sampler: Job? = null
    private var focus: AudioFocusRequest? = null

    private val mime = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) "audio/ogg" else "audio/mp4"

    /** Starts a new recording; false when the microphone could not be opened. The caller holds RECORD_AUDIO. */
    fun start(): Boolean {
        if (mutableState.value != RecorderState.IDLE) return false
        val output = File(context.cacheDir, "voice-${System.nanoTime()}.${if (mime == "audio/ogg") "ogg" else "m4a"}")
        val opened = runCatching {
            newRecorder(output).apply {
                prepare()
                start()
            }
        }.getOrElse {
            output.delete()
            return false
        }
        recorder = opened
        file = output
        allLevels.clear()
        recordedMs = 0L
        mutableLevels.value = emptyList()
        holdFocus()
        beginSegment()
        return true
    }

    private fun newRecorder(output: File): MediaRecorder {
        val made = if (Build.VERSION.SDK_INT >=
            Build.VERSION_CODES.S
        ) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        return made.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                setOutputFormat(MediaRecorder.OutputFormat.OGG)
                setAudioEncoder(MediaRecorder.AudioEncoder.OPUS)
                setAudioSamplingRate(48_000)
                setAudioEncodingBitRate(32_000)
            } else {
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(44_100)
                setAudioEncodingBitRate(64_000)
            }
            setAudioChannels(1)
            setOutputFile(output.path)
            setOnErrorListener { _, _, _ -> pause() }
        }
    }

    /** Pauses the capture; the counter stops and nothing is recorded until [resume]. */
    fun pause() {
        val active = recorder ?: return
        if (mutableState.value != RecorderState.RECORDING) return
        runCatching { active.pause() }
        endSegment()
        mutableState.value = RecorderState.PAUSED
    }

    /** Goes on recording in the same file after a pause; false when the microphone is gone. */
    fun resume(): Boolean {
        val active = recorder ?: return false
        if (mutableState.value != RecorderState.PAUSED) return false
        if (runCatching { active.resume() }.isFailure) return false
        mutableInterrupted.value = false
        holdFocus()
        beginSegment()
        return true
    }

    /** Ends the recording and returns it; null when it holds no sound, as a press too short to record does. */
    fun stop(): VoiceTake? {
        val active = recorder ?: return null
        if (mutableState.value == RecorderState.RECORDING) endSegment()
        val stopped = runCatching { active.stop() }.isSuccess
        val output = file
        release(active)
        if (!stopped || output == null || recordedMs <= 0) {
            output?.delete()
            return null
        }
        return VoiceTake(output, recordedMs, waveform(allLevels), mime)
    }

    /** Ends the recording and throws it away. */
    fun cancel() {
        val active = recorder ?: return
        if (mutableState.value == RecorderState.RECORDING) endSegment()
        runCatching { active.stop() }
        file?.delete()
        release(active)
    }

    private fun release(active: MediaRecorder) {
        sampler?.cancel()
        active.release()
        recorder = null
        file = null
        dropFocus()
        mutableState.value = RecorderState.IDLE
    }

    private fun beginSegment() {
        segmentStart = SystemClock.elapsedRealtime()
        mutableState.value = RecorderState.RECORDING
        sampler = scope.launch {
            while (isActive) {
                sample()
                mutableElapsed.value = recordedMs + SystemClock.elapsedRealtime() - segmentStart
                delay(SAMPLE_MS)
            }
        }
    }

    private fun endSegment() {
        sampler?.cancel()
        sampler = null
        recordedMs += SystemClock.elapsedRealtime() - segmentStart
        mutableElapsed.value = recordedMs
    }

    private fun sample() {
        val amplitude = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
        val previous = allLevels.lastOrNull() ?: 0f
        val smoothed = previous * (1 - SMOOTHING) + level(amplitude) * SMOOTHING
        allLevels += smoothed
        mutableLevels.value = allLevels.takeLast(LIVE_LEVELS)
    }

    /** Asks for the audio while recording; losing it, to a call for instance, pauses the recording. */
    private fun holdFocus() {
        if (focus != null) return
        val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
            .setAudioAttributes(attributes)
            .setOnAudioFocusChangeListener { change -> if (change < 0) scope.launch { interrupt() } }
            .build()
        audio.requestAudioFocus(request)
        focus = request
    }

    private fun dropFocus() {
        focus?.let(audio::abandonAudioFocusRequest)
        focus = null
        mutableInterrupted.value = false
    }

    /** Another app took the audio: the recording pauses, and says why until the person records on. */
    private fun interrupt() {
        if (mutableState.value != RecorderState.RECORDING) return
        pause()
        // Recording on asks for the audio again.
        focus?.let(audio::abandonAudioFocusRequest)
        focus = null
        mutableInterrupted.value = true
    }
}

/** A finished recording as the draft the core sends: its bytes, length and waveform. The file goes after. */
suspend fun VoiceTake.draft(): AttachmentDraft = withContext(Dispatchers.IO) {
    val bytes = file.readBytes()
    file.delete()
    AttachmentDraft(
        kind = AttachmentKind.VOICE,
        mime = mime,
        name = null,
        bytes = bytes,
        width = null,
        height = null,
        durationMs = durationMs.toULong(),
        waveform = waveform,
        thumbnail = ByteArray(0),
    )
}
