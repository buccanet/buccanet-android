package chat.buccanet.android.ui.newgroup

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.media.roomPhoto
import chat.buccanet.android.ui.Avatar
import chat.buccanet.android.ui.Face
import chat.buccanet.android.ui.theme.Spacing
import kotlinx.coroutines.launch
import uniffi.buccanet_ffi.DeviceKind

/** The size of the group's photo while it is chosen. */
private val PhotoSize = 96.dp

/** What the details step changes: the choices and the photo, which lives apart as bytes. */
class DetailsChange(val onChoices: (GroupChoices) -> Unit, val onPhoto: (ByteArray) -> Unit)

/** The group's photo, name and description; only the name is needed to go on. */
@Composable
fun DetailsStep(choices: GroupChoices, photo: ByteArray, change: DetailsChange, modifier: Modifier) {
    Column(
        modifier.verticalScroll(rememberScrollState()).padding(horizontal = Spacing.L),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.M),
    ) {
        GroupPhoto(choices.title, photo, change.onPhoto)
        OutlinedTextField(
            choices.title,
            { change.onChoices(choices.copy(title = it)) },
            Modifier.fillMaxWidth().testTag("group-title"),
            label = { Text(stringResource(R.string.dialogs_room_name)) },
            singleLine = true,
        )
        OutlinedTextField(
            choices.description,
            { change.onChoices(choices.copy(description = it)) },
            Modifier.fillMaxWidth().testTag("group-description"),
            label = { Text(stringResource(R.string.newgroup_description)) },
            minLines = 2,
            maxLines = 5,
        )
    }
}

/** The chosen photo, or the face the name makes; a tap picks a photo, and one chosen can be taken off. */
@Composable
private fun GroupPhoto(title: String, photo: ByteArray, onPhoto: (ByteArray) -> Unit) {
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { roomPhoto(resolver, uri)?.let(onPhoto) }
    }
    val launch = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    val bitmap =
        remember(photo) { photo.takeIf { it.isNotEmpty() }?.let { BitmapFactory.decodeByteArray(it, 0, it.size) } }
    val circle = Modifier.size(PhotoSize).clip(CircleShape).clickable { launch() }.testTag("group-photo")
    if (bitmap != null) {
        Image(bitmap.asImageBitmap(), stringResource(R.string.info_photo), circle, contentScale = ContentScale.Crop)
    } else {
        Box(circle) { Avatar(Face(title, DeviceKind.HUMAN, title), PhotoSize) }
    }
    if (bitmap == null) {
        TextButton(onClick = launch) { Text(stringResource(R.string.newgroup_photo_add)) }
    } else {
        TextButton(onClick = { onPhoto(ByteArray(0)) }) { Text(stringResource(R.string.newgroup_photo_remove)) }
    }
}
