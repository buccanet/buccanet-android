package chat.buccanet.android.ui.profile

import android.content.ContentResolver
import android.content.res.Resources
import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.failureText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import uniffi.buccanet_ffi.BuccanetException

/** A core failure is worded from its code; anything else went wrong while reading the image. */
@StringRes
private fun photoFailure(error: Throwable): Int =
    if (error is BuccanetException) failureText(error) else R.string.profile_unreadable_image

/**
 * Sets or removes this device's photo. The image is resized and sent to every room, which
 * takes a moment, so the screen shows a spinner until the core answers.
 */
@Stable
class PhotoEditor(
    private val session: Session,
    private val resolver: ContentResolver,
    private val resources: Resources,
    private val scope: CoroutineScope,
) {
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
                session.notify(resources.getString(photoFailure(error)))
            }
            busy = false
        }
    }
}

/** The photo editor of the profile screen, which reads images with the app's content resolver. */
@Composable
fun rememberPhotoEditor(session: Session): PhotoEditor {
    val resolver = LocalContext.current.contentResolver
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    return remember { PhotoEditor(session, resolver, resources, scope) }
}
