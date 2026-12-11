package chat.buccanet.android.ui.viewer

import android.graphics.Bitmap
import androidx.annotation.OptIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import java.io.File
import uniffi.buccanet_ffi.AttachmentView

/** How the viewer reads an attachment: its full picture, the thumbnail its message carried, and a file of it. */
class ViewerSource(
    val picture: suspend (AttachmentView, Int) -> Bitmap?,
    val thumbnail: suspend (AttachmentView) -> Bitmap?,
    val file: suspend (AttachmentView) -> File?,
)

/** The longest side the viewer decodes a picture at, enough for a zoom on a phone screen. */
private const val VIEWER_SIDE = 2400

/**
 * A photo at full screen: the thumbnail shows at once and the full picture replaces it once read, both fitted to the
 * screen. [zoom] carries its zoom, which resets when the page leaves the screen.
 */
@Composable
fun ImagePage(attachment: AttachmentView, source: ViewerSource, zoom: ZoomState, current: Boolean) {
    val thumb by produceState<Bitmap?>(null, attachment.id) { value = source.thumbnail(attachment) }
    val full by produceState<Bitmap?>(null, attachment.id) { value = source.picture(attachment, VIEWER_SIDE) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(current) { if (!current) zoom.reset() }
    Box(Modifier.fillMaxSize().zoomGestures(zoom, scope).testTag("viewer-image"), contentAlignment = Alignment.Center) {
        val shown = full ?: thumb
        if (shown != null) {
            Image(shown.asImageBitmap(), null, Modifier.fillMaxSize().zoomed(zoom), contentScale = ContentScale.Fit)
        }
        if (full == null) CircularProgressIndicator(Modifier.size(40.dp), color = Color.White)
    }
}

/**
 * A video at full screen in ExoPlayer with the player's own controls: play, pause, seek, volume through the phone's
 * keys, and its buffering wheel while it loads, so a wait never looks like a pause. It plays while its page is the
 * one shown, and the player is released when the page leaves.
 */
@OptIn(UnstableApi::class)
@Composable
fun VideoPage(attachment: AttachmentView, source: ViewerSource, current: Boolean) {
    val file by produceState<File?>(null, attachment.id) { value = source.file(attachment) }
    val thumb by produceState<Bitmap?>(null, attachment.id) { value = source.thumbnail(attachment) }
    val ready = file
    Box(Modifier.fillMaxSize().testTag("viewer-video"), contentAlignment = Alignment.Center) {
        if (ready == null || !current) {
            thumb?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
            if (ready == null) CircularProgressIndicator(Modifier.size(40.dp), color = Color.White)
            return@Box
        }
        VideoPlayer(ready)
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun VideoPlayer(file: File) {
    val context = LocalContext.current
    val player = remember(file) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(file.toURI().toString()))
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    AndroidView(
        factory = { viewContext ->
            PlayerView(viewContext).apply {
                this.player = player
                setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)
                controllerAutoShow = true
            }
        },
        modifier = Modifier.fillMaxSize().testTag("viewer-player"),
        onRelease = { it.player = null },
    )
}
