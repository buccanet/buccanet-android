package chat.buccanet.android.ui.profile

import android.content.ContentResolver
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import chat.buccanet.android.Session
import chat.buccanet.android.failureText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import uniffi.buccanet_ffi.BuccanetException

/** What the profile screen says when an image could not become a photo. */
const val UNREADABLE_IMAGE = "Buccanet couldn't use this image. Choose another one."

/** A core failure is worded from its code; anything else went wrong while reading the image. */
private fun photoFailure(error: Throwable): String = if (error is BuccanetException) failureText(error) else UNREADABLE_IMAGE

/**
 * Setting or removing this device's photo. The image is resized and sent to every room, which
 * takes a moment, so the screen shows a spinner until the core answers.
 */
@Stable
class PhotoEditor(private val session: Session, private val resolver: ContentResolver, private val scope: CoroutineScope) {
    var busy by mutableStateOf(false)
        private set

    fun choose(picked: Uri) = run { session.photos.choose(resolver, picked) }

    fun remove() = run { session.photos.remove() }

    private fun run(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            runCatching { action() }.onFailure { error ->
                android.util.Log.w("buccanet", "photo change failed", error)
                session.notify(photoFailure(error))
            }
            busy = false
        }
    }
}

@Composable
fun rememberPhotoEditor(session: Session): PhotoEditor {
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    return remember { PhotoEditor(session, resolver, scope) }
}
