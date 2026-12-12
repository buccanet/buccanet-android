package chat.buccanet.android.media

import uniffi.buccanet_ffi.attachmentMaxBytes
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import uniffi.buccanet_ffi.AttachmentDraft
import uniffi.buccanet_ffi.AttachmentKind
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** The longest side of a video as sent, and in HD. */
const val VIDEO_SIDE = 1280
const val VIDEO_SIDE_HD = 1920

/** The audio of a video, and the share of the size limit the video aims for, leaving room for the container. */
private const val AUDIO_BITS_PER_SECOND = 96_000
private const val SIZE_MARGIN = 0.9

/** The bitrate range of the video track: a floor that keeps it watchable, and caps by quality. */
private const val MIN_VIDEO_BITS = 150_000
private const val MAX_VIDEO_BITS = 2_500_000
private const val MAX_VIDEO_BITS_HD = 5_000_000

/** The prepared video is larger than the limit even at the lowest bitrate: it is too long to send. */
class VideoTooLargeException(val bytes: Long) : Exception("the video takes $bytes bytes")

/**
 * The video bitrate that keeps a video of [durationMs] within [maxBytes] once its audio and a margin are counted,
 * between a floor that keeps it watchable and a cap by quality.
 */
fun videoBitrate(durationMs: Long, hd: Boolean, maxBytes: Long): Int {
    val cap = if (hd) MAX_VIDEO_BITS_HD else MAX_VIDEO_BITS
    if (durationMs <= 0) return cap
    val seconds = durationMs / 1000.0
    val budget = maxBytes * 8 * SIZE_MARGIN / seconds - AUDIO_BITS_PER_SECOND
    return budget.toInt().coerceIn(MIN_VIDEO_BITS, cap)
}

/** An even size scaled so its longest side is at most [longest], as video encoders want. */
fun evenScaled(width: Int, height: Int, longest: Int): Pair<Int, Int> {
    val (w, h) = scaledSize(width, height, longest)
    return (w / 2 * 2).coerceAtLeast(2) to (h / 2 * 2).coerceAtLeast(2)
}

/** A part of a video to keep, from [startMs] to [endMs]. */
data class Trim(val startMs: Long, val endMs: Long)

/** What a video file says of itself: its upright size and its length. */
private class VideoFacts(val width: Int, val height: Int, val durationMs: Long)

private fun MediaMetadataRetriever.facts(): VideoFacts {
    val rotation = extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
    val w = extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
    val h = extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
    val duration = extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
    val turned = rotation % 180 != 0
    return VideoFacts(if (turned) h else w, if (turned) w else h, duration)
}

private fun readFacts(context: Context, uri: Uri): VideoFacts = MediaMetadataRetriever().run {
    try {
        setDataSource(context, uri)
        facts()
    } finally {
        release()
    }
}

/**
 * Prepares a picked video to send: transcoded by the platform encoder to H.264 with AAC audio, trimmed when asked,
 * its longest side at 1280 px or 1920 px in HD, at a bitrate that keeps it within the core's attachment limit, with
 * its size, length and a
 * thumbnail of at most 8 KB. Cancelling the coroutine cancels the export. Throws [VideoTooLargeException] when even
 * the lowest bitrate leaves it over the limit, and the export's own error when the video cannot be read.
 */
suspend fun prepareVideo(context: Context, uri: Uri, trim: Trim? = null, hd: Boolean = false): AttachmentDraft {
    val source = withContext(Dispatchers.IO) { readFacts(context, uri) }
    val length = trim?.let { it.endMs - it.startMs } ?: source.durationMs
    val output = File(context.cacheDir, "video-${System.nanoTime()}.mp4")
    try {
        val request =
            ExportRequest(uri, trim, evenScaled(source.width, source.height, if (hd) VIDEO_SIDE_HD else VIDEO_SIDE))
        val limit = attachmentMaxBytes().toLong()
        export(context, request, videoBitrate(length, hd, limit), output)
        return withContext(Dispatchers.IO) { draftOf(output, limit) }
    } finally {
        withContext(NonCancellable + Dispatchers.IO) { output.delete() }
    }
}

/** What one export reads, keeps and makes: the source, the part kept, and the output size. */
private class ExportRequest(val uri: Uri, val trim: Trim?, val size: Pair<Int, Int>)

private fun editedItem(request: ExportRequest): EditedMediaItem {
    val item = MediaItem.Builder().setUri(request.uri)
    request.trim?.let { trim ->
        item.setClippingConfiguration(
            MediaItem.ClippingConfiguration.Builder()
                .setStartPositionMs(trim.startMs)
                .setEndPositionMs(trim.endMs)
                .build(),
        )
    }
    val (width, height) = request.size
    val scale = Presentation.createForWidthAndHeight(width, height, Presentation.LAYOUT_SCALE_TO_FIT)
    return EditedMediaItem.Builder(item.build()).setEffects(Effects(emptyList(), listOf(scale))).build()
}

/** Runs the export on the main looper, as Transformer asks, and waits for it; cancelling cancels the export. */
private suspend fun export(context: Context, request: ExportRequest, bitrate: Int, output: File) =
    withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { continuation ->
            val encoders = DefaultEncoderFactory.Builder(context)
                .setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(bitrate).build())
                .build()
            val transformer = Transformer.Builder(context)
                .setVideoMimeType(MimeTypes.VIDEO_H264)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .setEncoderFactory(encoders)
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        continuation.resume(Unit)
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException,
                    ) {
                        continuation.resumeWithException(exportException)
                    }
                })
                .build()
            transformer.start(editedItem(request), output.path)
            continuation.invokeOnCancellation {
                android.os.Handler(android.os.Looper.getMainLooper()).post { transformer.cancel() }
            }
        }
    }

/** The prepared file as a draft: its bytes, its upright size and length, and a thumbnail from its first frame. */
private fun draftOf(output: File, limit: Long): AttachmentDraft {
    if (output.length() > limit) throw VideoTooLargeException(output.length())
    val retriever = MediaMetadataRetriever()
    try {
        retriever.setDataSource(output.path)
        val facts = retriever.facts()
        val frame = retriever.getFrameAtTime(0)
        val thumb = frame?.let { thumbnail(it).also { _ -> it.recycle() } } ?: ByteArray(0)
        return AttachmentDraft(
            kind = AttachmentKind.VIDEO,
            mime = MimeTypes.VIDEO_MP4,
            name = null,
            bytes = output.readBytes(),
            width = facts.width.toUInt(),
            height = facts.height.toUInt(),
            durationMs = facts.durationMs.toULong(),
            waveform = ByteArray(0),
            thumbnail = thumb,
        )
    } finally {
        retriever.release()
    }
}
