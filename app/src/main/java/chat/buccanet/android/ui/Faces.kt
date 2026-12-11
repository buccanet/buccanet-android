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

/** Holds the session's photos for every avatar that shows one. */
val LocalPhotos = staticCompositionLocalOf<Photos> { error("BuccanetApp provides the photos") }

/** Returns a photo by its id. A decoded photo shows at once and another shows once the core returns its image. */
@Composable
fun rememberPhoto(id: String): ImageBitmap? {
    val photos = LocalPhotos.current
    val bitmap by produceState(photos.cached(id)?.asImageBitmap(), id) {
        if (value == null) value = photos.bitmap(id)?.asImageBitmap()
    }
    return bitmap
}

/** Returns this phone's own face. The app registers people, so its kind is human. */
fun SessionState.ownFace() = Face(myName, DeviceKind.HUMAN, myDeviceId, ownPhoto)

/** Returns a room member's face. */
fun MemberInfo.face() = Face(name, kind, deviceId, photo)

/** Returns a contact's face. An agent contact takes the mark of its first device. */
fun Contact.face() = Face(name, kind, devices.firstOrNull() ?: personId, photo)

/** Returns the face of a device waiting to join. */
fun PendingJoin.face() = Face(name, kind, deviceId)

/** Returns an invitation's face. An invitation names its sender's person and carries no device id. */
fun Invitation.face() = Face(name, kind, personId)
