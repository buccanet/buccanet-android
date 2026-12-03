package chat.buccanet.android.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import chat.buccanet.android.Photos
import chat.buccanet.android.SessionState
import uniffi.buccanet_ffi.Contact
import uniffi.buccanet_ffi.DeviceKind
import uniffi.buccanet_ffi.Invitation
import uniffi.buccanet_ffi.MemberInfo
import uniffi.buccanet_ffi.PendingJoin

/** The session's photos, for every avatar that shows one. */
val LocalPhotos = staticCompositionLocalOf<Photos> { error("BuccanetApp provides the photos") }

/** A photo by its id: at once when already decoded, else once the core returns its image. */
@Composable
fun rememberPhoto(id: String): ImageBitmap? {
    val photos = LocalPhotos.current
    val bitmap by produceState(photos.cached(id)?.asImageBitmap(), id) {
        if (value == null) value = photos.bitmap(id)?.asImageBitmap()
    }
    return bitmap
}

/** This phone's own face; the app registers people, so its kind is human. */
fun SessionState.ownFace() = Face(myName, DeviceKind.HUMAN, myDeviceId, ownPhoto)

fun MemberInfo.face() = Face(name, kind, deviceId, photo)

/** A contact's face; an agent contact takes the mark of its first device. */
fun Contact.face() = Face(name, kind, devices.firstOrNull() ?: personId, photo)

fun PendingJoin.face() = Face(name, kind, deviceId)

/** An invitation names its sender's person; no device id comes with it. */
fun Invitation.face() = Face(name, kind, personId)
