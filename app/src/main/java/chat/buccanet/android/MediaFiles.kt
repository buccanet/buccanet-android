package chat.buccanet.android

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uniffi.buccanet_ffi.AttachmentDraft
import uniffi.buccanet_ffi.AttachmentView
import uniffi.buccanet_ffi.ChatMessage

/** The share of the app's memory the decoded pictures and thumbnails may take before the least used go. */
private const val PICTURE_MEMORY_SHARE = 8

/** The folder of cacheDir where attachments are written as files for the players, the viewer and sharing. */
private const val OPEN_DIR = "open"

/**
 * The attachments of messages: sending the ones the person prepared, and reading the ones the phone holds. The core
 * keeps the bytes in the media folder; this class decodes them for the bubbles and writes them as files when a
 * player or another app needs one.
 */
class MediaFiles internal constructor(private val session: Session) {
    private val pictures = object : LruCache<String, Bitmap>(
        (Runtime.getRuntime().maxMemory() / PICTURE_MEMORY_SHARE).toInt(),
    ) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    /** Sends prepared attachments as one message with [caption], answering [replyTo] when it names a message. */
    suspend fun send(
        roomId: String,
        caption: String,
        drafts: List<AttachmentDraft>,
        replyTo: String? = null,
    ): ChatMessage? {
        val instance = session.client ?: return null
        return runCatching { session.core { instance.queueMedia(roomId, caption, drafts, replyTo) } }
            .onSuccess { session.conversations.sent(it) }
            .onFailure(session::fail)
            .getOrNull()
    }

    /** The thumbnail the message carried, decoded; it shows before any byte of the attachment arrives. */
    suspend fun thumbnail(attachment: AttachmentView): Bitmap? {
        val key = "thumb/${attachment.id}"
        pictures.get(key)?.let { return it }
        val instance = session.client ?: return null
        val bytes = session.core { instance.mediaThumbnail(attachment.id) } ?: return null
        return decode(bytes, Int.MAX_VALUE)?.also { pictures.put(key, it) }
    }

    /** The picture of an image attachment the phone holds, decoded to about [longest] pixels on its longest side. */
    suspend fun picture(attachment: AttachmentView, longest: Int): Bitmap? {
        val key = "full/${attachment.id}/$longest"
        pictures.get(key)?.let { return it }
        val bytes = bytes(attachment.id) ?: return null
        return decode(bytes, longest)?.also { pictures.put(key, it) }
    }

    /** The bytes of an attachment, once the phone holds them whole. */
    suspend fun bytes(attachmentId: String): ByteArray? {
        val instance = session.client ?: return null
        return session.core { instance.media(attachmentId) }
    }

    /**
     * The attachment as a file in the app's cache, for ExoPlayer, the viewer and sharing; null until the phone holds
     * its bytes. The file is written once and kept until the cache is cleared.
     */
    suspend fun file(attachment: AttachmentView): File? {
        val folder = File(session.context.cacheDir, OPEN_DIR).apply { mkdirs() }
        val file = File(folder, "${attachment.id}.${extension(attachment)}")
        if (file.exists()) return file
        val bytes = bytes(attachment.id) ?: return null
        return withContext(Dispatchers.IO) { file.apply { writeBytes(bytes) } }
    }

    /** Stops sending an attachment; its bubble offers Retry. */
    suspend fun cancel(roomId: String, attachmentId: String) {
        val instance = session.client ?: return
        runCatching { session.core { instance.cancelUpload(roomId, attachmentId) } }.onFailure(session::fail)
    }

    /** Sends an attachment again from the first chunk the relay did not take. */
    suspend fun resume(roomId: String, attachmentId: String) {
        val instance = session.client ?: return
        runCatching { session.core { instance.resumeUpload(roomId, attachmentId) } }.onFailure(session::fail)
    }

    private suspend fun decode(bytes: ByteArray, longest: Int): Bitmap? = withContext(Dispatchers.Default) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= longest) sample *= 2
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
    }
}

/** A file extension from an attachment's name, or from its type. */
fun extension(attachment: AttachmentView): String {
    val named = attachment.name?.substringAfterLast('.', "")?.takeIf { it.isNotEmpty() && it.length <= 5 }
    return named ?: android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(attachment.mime) ?: "bin"
}
