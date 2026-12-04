package chat.buccanet.android.ui.friends

import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FriendNamesTest {
    @Test
    fun aLinkAddsByItsCardAndAnythingElseIsAName() {
        val link = "https://app.buccanet.com/contact#eyJjaGFpbiI6W119"
        assertEquals(FriendTarget.Link(link), friendTarget("  $link "))
        assertEquals(FriendTarget.Name("@funnyMonkey"), friendTarget("@funnyMonkey"))
        assertEquals(FriendTarget.Name("FUNNY MONKEY"), friendTarget(" FUNNY MONKEY "))
        assertNull(friendTarget("   "))
    }

    @Test
    fun theCountdownReadsMinutesAndSecondsUntilTheNameExpires() {
        val expiry = expiryOf("2026-12-04T10:10:00Z")
        assertEquals(expiry, expiryOf("2026-12-04T12:10:00+02:00"))
        assertEquals("10:00", timeLeft(expiry, Instant.parse("2026-12-04T10:00:00Z")))
        assertEquals("0:01", timeLeft(expiry, Instant.parse("2026-12-04T10:09:59Z")))
        assertNull(timeLeft(expiry, Instant.parse("2026-12-04T10:10:00Z")))
    }

    /** A contact link of the size the core makes reads back whole from the drawn modules. */
    @Test
    fun theQrCodeOfAContactLinkDecodesToTheLink() {
        val link = "https://app.buccanet.com/contact#" + "eyJjaGFpbiI6W10sImFib3V0Ijp7fX0".repeat(40)
        val matrix = qrMatrix(link)
        val black = 0xFF000000.toInt()
        val white = 0xFFFFFFFF.toInt()
        val pixels = IntArray(matrix.size * matrix.size) { cell ->
            if (matrix[cell % matrix.size, cell / matrix.size]) black else white
        }
        val bitmap = BinaryBitmap(HybridBinarizer(RGBLuminanceSource(matrix.size, matrix.size, pixels)))
        val decoded = QRCodeReader().decode(bitmap, mapOf(DecodeHintType.PURE_BARCODE to true))
        assertEquals(link, decoded.text)
    }
}
