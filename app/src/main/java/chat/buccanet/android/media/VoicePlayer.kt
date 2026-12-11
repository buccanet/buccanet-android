package chat.buccanet.android.media

import android.content.Context
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

/** How often the position of the playing message is read. */
private const val TICK_MS = 50L

/** The speeds a voice message plays at, in the order a tap cycles through them. */
val VoiceSpeeds = listOf(1f, 1.5f, 2f)

/** A voice message to play: where it is, and the file of its bytes. */
data class VoiceItem(val roomId: String, val messageId: String, val attachmentId: String, val file: File)

/** The voice message the app plays, and how far it got. */
data class Playback(
    val roomId: String,
    val messageId: String,
    val attachmentId: String,
    val positionMs: Long,
    val durationMs: Long,
    val playing: Boolean,
    val speed: Float,
)

/**
 * The one player of voice messages for the whole app, so a message goes on playing outside its room and only one ever
 * plays. When a message ends, the next one [nextAfter] names plays. The speed stays from one message to the next and
 * keeps the voice's pitch. At the ear, the sound moves to the earpiece. Call from the main thread.
 */
class VoicePlayer(context: Context) {
    private val app = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mutable = MutableStateFlow<Playback?>(null)
    private var current: VoiceItem? = null
    private var ticker: Job? = null
    private var speed = VoiceSpeeds.first()
    private val earpiece = Earpiece(app) { near -> player.setAudioAttributes(attributes(near), !near) }

    /** The message playing or paused, or null when none is. */
    val playback: StateFlow<Playback?> = mutable

    /** The voice message to play after one ends, such as the next one in its room; null stops there. */
    var nextAfter: (VoiceItem) -> VoiceItem? = { null }

    private val player: ExoPlayer by lazy {
        ExoPlayer.Builder(app).build().apply {
            setAudioAttributes(attributes(near = false), true)
            addListener(listener)
        }
    }

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            publish()
            if (isPlaying) earpiece.start()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) publish()
            if (playbackState == Player.STATE_ENDED) ended()
        }
    }

    private fun attributes(near: Boolean): AudioAttributes = AudioAttributes.Builder()
        .setUsage(if (near) C.USAGE_VOICE_COMMUNICATION else C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
        .build()

    /** Plays a voice message from its start, in place of the one playing. */
    fun play(item: VoiceItem) {
        current = item
        player.setMediaItem(MediaItem.fromUri(Uri.fromFile(item.file)))
        player.setPlaybackSpeed(speed)
        player.prepare()
        player.play()
        startTicking()
        publish()
    }

    /** Pauses the message playing, or plays the paused one on from where it stopped. */
    fun toggle() {
        if (current == null) return
        if (player.isPlaying) player.pause() else player.play()
        publish()
    }

    /** Moves the message to [positionMs]; the state shows the asked position at once. */
    fun seek(positionMs: Long) {
        if (current == null) return
        player.seekTo(positionMs)
        mutable.update { it?.copy(positionMs = positionMs) }
    }

    /** Goes to the next speed, 1x, 1.5x then 2x, keeping the position. */
    fun cycleSpeed() {
        speed = VoiceSpeeds[(VoiceSpeeds.indexOf(speed) + 1) % VoiceSpeeds.size]
        player.setPlaybackSpeed(speed)
        publish()
    }

    /** Stops playing and lets the sensor, the earpiece and the screen go. */
    fun stop() {
        current = null
        ticker?.cancel()
        ticker = null
        if (mutable.value != null) player.stop()
        earpiece.stop()
        mutable.value = null
    }

    private fun ended() {
        val done = current ?: return stop()
        val next = nextAfter(done)
        if (next != null) play(next) else stop()
    }

    private fun startTicking() {
        if (ticker?.isActive == true) return
        ticker = scope.launch {
            while (isActive) {
                if (player.isPlaying) publish()
                delay(TICK_MS)
            }
        }
    }

    private fun publish() {
        val item = current ?: return
        val duration = player.duration.takeIf { it != C.TIME_UNSET } ?: 0L
        mutable.value = Playback(
            roomId = item.roomId,
            messageId = item.messageId,
            attachmentId = item.attachmentId,
            positionMs = player.currentPosition.coerceAtLeast(0L),
            durationMs = duration,
            playing = player.isPlaying || (player.playWhenReady && player.playbackState == Player.STATE_BUFFERING),
            speed = speed,
        )
        if (!player.isPlaying && !player.playWhenReady) earpiece.stop()
    }
}
