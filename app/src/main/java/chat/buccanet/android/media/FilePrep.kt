package chat.buccanet.android.media

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uniffi.buccanet_ffi.AttachmentDraft
import uniffi.buccanet_ffi.AttachmentKind

/** The type of a document whose type the phone does not say. */
private const val UNKNOWN_MIME = "application/octet-stream"

/** A picked document's name and size as the phone lists it. */
data class DocumentFacts(val name: String?, val size: Long?)

/** Reads a document's display name and size, either missing when the provider does not say. */
fun documentFacts(resolver: ContentResolver, uri: Uri): DocumentFacts {
    val columns = arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
    return resolver.query(uri, columns, null, null, null)?.use { cursor ->
        if (!cursor.moveToFirst()) return@use null
        val name = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME).takeIf { it >= 0 }?.let(cursor::getString)
        val sizeColumn = cursor.getColumnIndex(OpenableColumns.SIZE)
        val size = if (sizeColumn >= 0 && !cursor.isNull(sizeColumn)) cursor.getLong(sizeColumn) else null
        DocumentFacts(name, size)
    } ?: DocumentFacts(null, null)
}

/**
 * A picked document as it is sent, its bytes unchanged, with its name and type. Read off the main thread; null when
 * the document cannot be opened.
 */
suspend fun prepareFile(resolver: ContentResolver, uri: Uri): AttachmentDraft? = withContext(Dispatchers.IO) {
    val facts = documentFacts(resolver, uri)
    val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return@withContext null
    AttachmentDraft(
        kind = AttachmentKind.FILE,
        mime = resolver.getType(uri) ?: UNKNOWN_MIME,
        name = facts.name ?: uri.lastPathSegment,
        bytes = bytes,
        width = null,
        height = null,
        durationMs = null,
        waveform = ByteArray(0),
        thumbnail = ByteArray(0),
    )
}
