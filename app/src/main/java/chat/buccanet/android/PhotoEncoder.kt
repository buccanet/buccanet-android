package chat.buccanet.android

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import java.io.ByteArrayOutputStream

/** The side of a profile photo, in pixels. */
const val PHOTO_SIDE = 256

/** The core takes a photo of 64 KB at most. */
const val PHOTO_LIMIT = 64 * 1024

private const val FIRST_QUALITY = 85
private const val QUALITY_STEP = 5
private const val LAST_QUALITY = 20

/** A picked image the app could not turn into a photo small enough for the core. */
class PhotoTooLarge : Exception("the photo stays above $PHOTO_LIMIT bytes at the lowest quality")

/**
 * The JPEG qualities tried in turn, from 85 down to 20 in steps of 5: the first encoding under
 * [limit] bytes is kept.
 */
fun firstUnder(limit: Int, encode: (quality: Int) -> ByteArray): ByteArray? =
    (FIRST_QUALITY downTo LAST_QUALITY step QUALITY_STEP).asSequence().map(encode).firstOrNull { it.size < limit }

/**
 * Turns an image from the photo picker into a profile photo: the centre square, scaled to
 * [PHOTO_SIDE] pixels, as a JPEG under [PHOTO_LIMIT]. Blocking; callers run it off the main thread.
 */
fun encodePhoto(resolver: ContentResolver, uri: Uri): ByteArray {
    val photo = onWhite(centreSquare(decode(resolver, uri)).scale(PHOTO_SIDE, PHOTO_SIDE))
    return firstUnder(PHOTO_LIMIT) { quality -> jpeg(photo, quality) } ?: throw PhotoTooLarge()
}

/** Decodes the image upright, sampled down so its short side stays near twice the photo's side. */
private fun decode(resolver: ContentResolver, uri: Uri): Bitmap =
    ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
        val shortSide = minOf(info.size.width, info.size.height)
        decoder.setTargetSampleSize(maxOf(1, shortSide / (PHOTO_SIDE * 2)))
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    }

private fun centreSquare(bitmap: Bitmap): Bitmap {
    val side = minOf(bitmap.width, bitmap.height)
    return Bitmap.createBitmap(bitmap, (bitmap.width - side) / 2, (bitmap.height - side) / 2, side, side)
}

/** JPEG has no transparency: a transparent image is drawn on white. */
private fun onWhite(bitmap: Bitmap): Bitmap {
    if (!bitmap.hasAlpha()) return bitmap
    val flat = createBitmap(bitmap.width, bitmap.height)
    Canvas(flat).apply { drawColor(Color.WHITE) }.drawBitmap(bitmap, 0f, 0f, null)
    return flat
}

private fun jpeg(bitmap: Bitmap, quality: Int): ByteArray =
    ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.JPEG, quality, it) }.toByteArray()
