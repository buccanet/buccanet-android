package chat.buccanet.android.ui.attach

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import chat.buccanet.android.R
import chat.buccanet.android.ui.conversation.SheetInsets
import chat.buccanet.android.ui.theme.Spacing
import java.io.File

/** The most photos and videos one pick takes, the Photo Picker's own numbered selection. */
private const val MOST_PICKED = 20

/** What the attach sheet leads to besides picking: a poll or an event. */
class AttachRoutes(
    val onPicked: (List<Uri>, Boolean) -> Unit,
    val onPoll: () -> Unit,
    val onEvent: () -> Unit,
    val onContact: () -> Unit,
)

/** A file in the cache for the camera to write a photo or a video into, shared with it through the FileProvider. */
private fun cameraUri(context: Context, extension: String): Uri {
    val folder = File(context.cacheDir, "camera").apply { mkdirs() }
    val file = File(folder, "capture-${System.currentTimeMillis()}.$extension")
    return FileProvider.getUriForFile(context, "${context.packageName}.files", file)
}

/**
 * The attach sheet over the composer: Gallery through the system Photo Picker with its numbered multiple choice,
 * Camera for a photo or a video, Document, then Poll and Event. A second tap on the attach button or a tap outside
 * closes it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttachSheet(routes: AttachRoutes, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val pick = { uris: List<Uri>, documents: Boolean ->
        onDismiss()
        if (uris.isNotEmpty()) routes.onPicked(uris, documents)
    }
    val gallery =
        rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MOST_PICKED)) {
            pick(it, false)
        }
    val documents =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { pick(it, true) }
    val photoTarget = remember { arrayOfNulls<Uri>(1) }
    val photo = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        photoTarget[0]?.let { if (taken) pick(listOf(it), false) else onDismiss() }
    }
    val video = rememberLauncherForActivityResult(ActivityResultContracts.CaptureVideo()) { taken ->
        photoTarget[0]?.let { if (taken) pick(listOf(it), false) else onDismiss() }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, contentWindowInsets = { SheetInsets }) {
        FlowRow(
            Modifier.fillMaxWidth().padding(Spacing.L).testTag("attach-sheet"),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalArrangement = Arrangement.spacedBy(Spacing.L),
        ) {
            Tile(R.drawable.ic_image, R.string.attach_gallery, "attach-gallery") {
                gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
            }
            Tile(R.drawable.ic_camera, R.string.attach_camera, "attach-camera") {
                photo.launch(cameraUri(context, "jpg").also { photoTarget[0] = it })
            }
            Tile(R.drawable.ic_video, R.string.attach_video, "attach-video") {
                video.launch(cameraUri(context, "mp4").also { photoTarget[0] = it })
            }
            Tile(R.drawable.ic_document, R.string.attach_document, "attach-document") {
                documents.launch(arrayOf("*/*"))
            }
            Tile(R.drawable.ic_poll, R.string.attach_poll, "attach-poll") {
                onDismiss()
                routes.onPoll()
            }
            Tile(R.drawable.ic_event, R.string.attach_event, "attach-event") {
                onDismiss()
                routes.onEvent()
            }
            Tile(R.drawable.ic_contacts, R.string.attach_contact, "attach-contact") {
                onDismiss()
                routes.onContact()
            }
        }
    }
}

@Composable
private fun Tile(@DrawableRes icon: Int, @StringRes label: Int, tag: String, onClick: () -> Unit) {
    Column(
        Modifier.width(88.dp).clickable(onClick = onClick).padding(Spacing.XS).testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.S),
    ) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
            Icon(painterResource(icon), null, Modifier.padding(Spacing.L).size(24.dp))
        }
        Text(stringResource(label), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}
