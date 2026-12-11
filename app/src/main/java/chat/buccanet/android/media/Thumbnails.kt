package chat.buccanet.android.media

import android.graphics.Bitmap
import java.io.ByteArrayOutputStream

/** The most bytes a thumbnail takes, as the core asks of every attachment. */
const val THUMBNAIL_MAX_BYTES = 8 * 1024

/** The longest side a thumbnail starts at; it shrinks further when the quality alone cannot fit it. */
private const val THUMBNAIL_SIDE = 96

/** The JPEG qualities tried in turn, from the best one down. */
private val Qualities = listOf(70, 60, 50, 40, 30, 20)

/** The size of a bitmap scaled so its longest side is at most [longest], keeping its aspect ratio. */
fun scaledSize(width: Int, height: Int, longest: Int): Pair<Int, Int> {
    val side = maxOf(width, height)
    if (side <= longest) return width to height
    val w = (width.toLong() * longest / side).toInt()
    val h = (height.toLong() * longest / side).toInt()
    return maxOf(1, w) to maxOf(1, h)
}

/** A bitmap scaled so its longest side is at most [longest]; the same bitmap when it is already small enough. */
fun Bitmap.scaledTo(longest: Int): Bitmap {
    val (w, h) = scaledSize(width, height, longest)
    return if (w == width && h == height) this else Bitmap.createScaledBitmap(this, w, h, true)
}

/** A bitmap as JPEG at [quality]. */
fun Bitmap.jpeg(quality: Int): ByteArray =
    ByteArrayOutputStream().also { compress(Bitmap.CompressFormat.JPEG, quality, it) }.toByteArray()

/**
 * A JPEG thumbnail of at most 8 KB: the bitmap scaled to about 96 px on its longest side, its quality lowered until it
 * fits, and its size halved when even the lowest quality does not.
 */
fun thumbnail(bitmap: Bitmap): ByteArray {
    var side = THUMBNAIL_SIDE
    while (true) {
        val small = bitmap.scaledTo(side)
        val fitting = Qualities.firstNotNullOfOrNull { quality ->
            small.jpeg(quality).takeIf { it.size <= THUMBNAIL_MAX_BYTES }
        }
        if (small !== bitmap) small.recycle()
        if (fitting != null || side <= 8) return fitting ?: ByteArray(0)
        side /= 2
    }
}
