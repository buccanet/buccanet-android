package chat.buccanet.android.media

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.RectF
import android.media.ExifInterface
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uniffi.buccanet_ffi.AttachmentDraft
import uniffi.buccanet_ffi.AttachmentKind

/** The longest side of a photo as sent, and in HD. */
const val PHOTO_SIDE = 1600
const val PHOTO_SIDE_HD = 3000

/** The JPEG quality of a photo as sent. */
private const val PHOTO_QUALITY = 80

/** A room photo: a square of this side, under 64 KB. */
private const val ROOM_PHOTO_SIDE = 512
private const val ROOM_PHOTO_MAX_BYTES = 64 * 1024

/**
 * What the person did to a photo before sending it: quarter turns clockwise, a crop of the turned photo in fractions
 * of its width and height, and a drawing laid over the result at its full size. The original stays untouched.
 */
data class ImageEdit(val rotationQuarterTurns: Int = 0, val crop: RectF? = null, val overlay: Bitmap? = null)

/** The smallest power of two sample that keeps both sides at least [target] on the longest side. */
fun sampleSize(width: Int, height: Int, target: Int): Int {
    var sample = 1
    while (maxOf(width, height) / (sample * 2) >= target) sample *= 2
    return sample
}

/**
 * Decodes a picked photo near the size it is sent at, never the whole original: its bounds first, then a power of
 * two sample. The photo comes upright, by its EXIF orientation.
 */
fun decodeUpright(resolver: ContentResolver, uri: Uri, longest: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    // A bounds only decode returns no bitmap; the size lands in the options.
    val source = resolver.openInputStream(uri) ?: return null
    source.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val options =
        BitmapFactory.Options().apply { inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, longest) }
    val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) } ?: return null
    val turn = resolver.openInputStream(uri)?.use { exifDegrees(ExifInterface(it)) } ?: 0
    return decoded.rotated(turn)
}

/** The clockwise turn an EXIF orientation asks for. Mirrored orientations are rare in phone photos and read as turns. */
private fun exifDegrees(exif: ExifInterface): Int = when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, 0)) {
    ExifInterface.ORIENTATION_ROTATE_90, ExifInterface.ORIENTATION_TRANSPOSE -> 90
    ExifInterface.ORIENTATION_ROTATE_180, ExifInterface.ORIENTATION_FLIP_VERTICAL -> 180
    ExifInterface.ORIENTATION_ROTATE_270, ExifInterface.ORIENTATION_TRANSVERSE -> 270
    else -> 0
}

/** The bitmap turned clockwise by [degrees]; the same bitmap for no turn. */
fun Bitmap.rotated(degrees: Int): Bitmap {
    val turn = ((degrees % 360) + 360) % 360
    if (turn == 0) return this
    val turned = Bitmap.createBitmap(this, 0, 0, width, height, Matrix().apply { postRotate(turn.toFloat()) }, true)
    if (turned !== this) recycle()
    return turned
}

/** Applies the person's turn, crop and drawing to a decoded photo. */
fun Bitmap.edited(edit: ImageEdit): Bitmap {
    var result = rotated(edit.rotationQuarterTurns * 90)
    edit.crop?.let { crop ->
        val area = Rect(
            (crop.left * result.width).toInt().coerceIn(0, result.width - 1),
            (crop.top * result.height).toInt().coerceIn(0, result.height - 1),
            (crop.right * result.width).toInt().coerceIn(1, result.width),
            (crop.bottom * result.height).toInt().coerceIn(1, result.height),
        )
        if (area.width() > 0 && area.height() > 0 && (area.width() < result.width || area.height() < result.height)) {
            val cropped = Bitmap.createBitmap(result, area.left, area.top, area.width(), area.height())
            if (cropped !== result) result.recycle()
            result = cropped
        }
    }
    val overlay = edit.overlay ?: return result
    val drawn = if (result.isMutable) result else result.copy(Bitmap.Config.ARGB_8888, true).also { result.recycle() }
    Canvas(drawn).drawBitmap(overlay, null, Rect(0, 0, drawn.width, drawn.height), null)
    return drawn
}

/**
 * Prepares a picked photo to send: decoded near its size, upright, edited as the person chose, its longest side at
 * 1600 px or 3000 px in HD, as JPEG at quality 80, with its size and a thumbnail of at most 8 KB. Runs off the main
 * thread; null when the photo cannot be read.
 */
suspend fun prepareImage(
    resolver: ContentResolver,
    uri: Uri,
    edit: ImageEdit = ImageEdit(),
    hd: Boolean = false,
): AttachmentDraft? = withContext(Dispatchers.Default) {
    val side = if (hd) PHOTO_SIDE_HD else PHOTO_SIDE
    val decoded = decodeUpright(resolver, uri, side) ?: return@withContext null
    val photo = decoded.edited(edit).scaledTo(side)
    val draft = AttachmentDraft(
        kind = AttachmentKind.IMAGE,
        mime = "image/jpeg",
        name = null,
        bytes = photo.jpeg(PHOTO_QUALITY),
        width = photo.width.toUInt(),
        height = photo.height.toUInt(),
        durationMs = null,
        waveform = ByteArray(0),
        thumbnail = thumbnail(photo),
    )
    photo.recycle()
    draft
}

/**
 * A room's photo: the centre square of the picked image, 512 px, as JPEG with its quality lowered until it is under
 * 64 KB. Null when the image cannot be read.
 */
suspend fun roomPhoto(resolver: ContentResolver, uri: Uri): ByteArray? = withContext(Dispatchers.Default) {
    val decoded = decodeUpright(resolver, uri, ROOM_PHOTO_SIDE) ?: return@withContext null
    val side = minOf(decoded.width, decoded.height)
    val square = Bitmap.createBitmap(decoded, (decoded.width - side) / 2, (decoded.height - side) / 2, side, side)
    val photo = square.scaledTo(ROOM_PHOTO_SIDE)
    var quality = 90
    var bytes = photo.jpeg(quality)
    while (bytes.size >= ROOM_PHOTO_MAX_BYTES && quality > 20) {
        quality -= 10
        bytes = photo.jpeg(quality)
    }
    bytes
}
