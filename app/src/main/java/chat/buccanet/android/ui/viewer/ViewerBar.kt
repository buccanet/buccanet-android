package chat.buccanet.android.ui.viewer

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import chat.buccanet.android.R
import chat.buccanet.android.ui.localTime
import chat.buccanet.android.ui.theme.Spacing
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.launch

/** The ink of the viewer's bar, on the dark ground whatever the theme. */
private val BarInk = Color.White

/**
 * Over the medium: close, who sent it and when, where it stands among the room's media, then Share and Save. The bar
 * sits on a fade to black so it reads over a light photo.
 */
@Composable
fun ViewerBar(
    item: ViewerItem,
    page: Int,
    count: Int,
    source: ViewerSource,
    onNotice: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fade = Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent))
    Row(
        modifier.fillMaxWidth().background(fade).windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = Spacing.XS, vertical = Spacing.S).testTag("viewer-bar"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onClose, modifier = Modifier.testTag("viewer-close")) {
            Icon(painterResource(R.drawable.ic_close), stringResource(R.string.viewer_close), tint = BarInk)
        }
        Column(Modifier.weight(1f).padding(horizontal = Spacing.S)) {
            Text(
                item.message.authorName,
                color = BarInk,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                stringResource(R.string.viewer_when, sentAt(item.message.at), page + 1, count),
                color = BarInk.copy(alpha = 0.8f),
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
            )
        }
        ShareButton(item, source)
        SaveButton(item, source, onNotice)
    }
}

/** When a message was sent, in the phone's zone and the short style of its language. */
@Composable
private fun sentAt(at: String): String {
    val zone = remember { ZoneId.systemDefault() }
    val format = remember { DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT) }
    return remember(at) { runCatching { localTime(at, zone).format(format) }.getOrDefault(at) }
}

@Composable
private fun ShareButton(item: ViewerItem, source: ViewerSource) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val title = stringResource(R.string.viewer_share_title)
    IconButton(
        onClick = { scope.launch { source.file(item.attachment)?.let { share(context, item.attachment, it, title) } } },
        modifier = Modifier.testTag("viewer-share"),
    ) { Icon(painterResource(R.drawable.ic_share), stringResource(R.string.viewer_share), tint = BarInk) }
}

/**
 * Saves the medium to the gallery. Android 9 asks for the storage permission first and saves once it is given; from
 * Android 10 no permission is needed.
 */
@Composable
private fun SaveButton(item: ViewerItem, source: ViewerSource, onNotice: (String) -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val run = {
        scope.launch {
            val file = source.file(item.attachment)
            val words = if (file == null) {
                resources.getString(R.string.viewer_not_yet)
            } else {
                runCatching { save(context, item.attachment, file) }
                    .map { resources.getString(R.string.viewer_saved, it) }
                    .getOrElse { resources.getString(R.string.viewer_save_failed) }
            }
            onNotice(words)
        }
        Unit
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) run() else onNotice(resources.getString(R.string.viewer_save_denied))
    }
    IconButton(
        onClick = {
            if (savesWithoutPermission) run() else permission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        },
        modifier = Modifier.testTag("viewer-save"),
    ) { Icon(painterResource(R.drawable.ic_download), stringResource(R.string.viewer_save), tint = BarInk) }
}
