package chat.buccanet.android.ui.friends

import android.content.Context
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Scans a QR code with Google's code scanner. It runs in Play services and hands back only the
 * code's text, so the app needs no camera permission. Null when the person closes the scanner.
 */
suspend fun scanCode(context: Context): String? = suspendCancellableCoroutine { continuation ->
    val options = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).enableAutoZoom().build()
    GmsBarcodeScanning.getClient(context, options).startScan()
        .addOnSuccessListener { barcode -> continuation.resume(barcode.rawValue) }
        .addOnCanceledListener { continuation.resume(null) }
        .addOnFailureListener { error -> continuation.resumeWithException(error) }
}
