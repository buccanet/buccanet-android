package chat.buccanet.android.ui.friends

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import chat.buccanet.android.ui.theme.Buccanet
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/** The modules of a QR code, its quiet zone included, one cell each. */
class QrMatrix(val size: Int, private val dark: BooleanArray) {
    operator fun get(x: Int, y: Int): Boolean = dark[y * size + x]
}

/** The 4 module quiet zone the QR standard asks around a code. */
private const val QUIET_ZONE = 4

/**
 * Encodes [text] on this phone with ZXing. A contact link carries a whole person card, about 1.3 KB,
 * so the lowest error correction keeps the code at the fewest modules a camera has to resolve.
 */
fun qrMatrix(text: String): QrMatrix {
    val hints = mapOf(
        EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.L,
        EncodeHintType.MARGIN to QUIET_ZONE,
        EncodeHintType.CHARACTER_SET to "UTF-8",
    )
    // A requested size of 0 gives one pixel per module.
    val bits = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, hints)
    val size = bits.width
    return QrMatrix(size, BooleanArray(size * size) { bits[it % size, it / size] })
}

/** A QR code drawn module for module in the preset's code tint, scaled without smoothing. */
@Composable
fun QrCode(matrix: QrMatrix, description: String, modifier: Modifier = Modifier) {
    val tint = Buccanet.accents.code
    val image = remember(matrix, tint) {
        val ink = tint.ink.toArgb()
        val fill = tint.fill.toArgb()
        val pixels = IntArray(matrix.size * matrix.size) { cell ->
            if (matrix[cell % matrix.size, cell / matrix.size]) ink else fill
        }
        Bitmap.createBitmap(pixels, matrix.size, matrix.size, Bitmap.Config.ARGB_8888).asImageBitmap()
    }
    Image(image, description, modifier, contentScale = ContentScale.FillBounds, filterQuality = FilterQuality.None)
}
