package chat.buccanet.android.ui.attach

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.text.format.Formatter
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.media.Trim
import chat.buccanet.android.media.decodeUpright
import chat.buccanet.android.media.documentFacts
import chat.buccanet.android.ui.theme.Spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The frame of a video nearest [atMs], scaled to about a screen. */
private fun videoFrame(context: Context, uri: Uri, atMs: Long): Bitmap? = runCatching {
    MediaMetadataRetriever().use { retriever ->
        retriever.setDataSource(context, uri)
        retriever.getScaledFrameAtTime(atMs * 1000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 1080, 1080)
    }
}.getOrNull()

private fun videoLength(context: Context, uri: Uri): Long = runCatching {
    MediaMetadataRetriever().use {
        it.setDataSource(context, uri)
        it.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLong()
    }
}.getOrNull() ?: 0L

/** Minutes and seconds, as a video's length reads. */
fun clock(ms: Long): String {
    val seconds = ms / 1000
    return "%d:%02d".format(seconds / 60, seconds % 60)
}

/**
 * A picked video with two handles over its length: the frame shown follows the handle moved, and only the part
 * between them is sent. The export starts once the person sends.
 */
@Composable
fun VideoTrimmer(item: Picked) {
    val context = LocalContext.current
    val length by produceState(0L, item.uri) { value = withContext(Dispatchers.IO) { videoLength(context, item.uri) } }
    var range by remember(length) {
        mutableStateOf(item.trim?.let { it.startMs.toFloat()..it.endMs.toFloat() } ?: 0f..length.toFloat())
    }
    var at by remember { mutableStateOf(0L) }
    val frame by produceState<Bitmap?>(null, item.uri, at) {
        value = withContext(Dispatchers.IO) { videoFrame(context, item.uri, at) }
    }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            frame?.let {
                Image(
                    it.asImageBitmap(),
                    null,
                    Modifier.fillMaxSize().testTag("video-frame"),
                    contentScale = ContentScale.Fit,
                )
            }
            Icon(painterResource(R.drawable.ic_play), null, Modifier.size(56.dp), tint = Color.White)
        }
        if (length > 0) {
            RangeSlider(
                value = range,
                onValueChange = { moved ->
                    at = (if (moved.start != range.start) moved.start else moved.endInclusive).toLong()
                    range = moved
                },
                onValueChangeFinished = {
                    val whole = range.start <= 0f && range.endInclusive >= length
                    item.trim = if (whole) null else Trim(range.start.toLong(), range.endInclusive.toLong())
                },
                valueRange = 0f..length.toFloat(),
                // The handles reach the screen's edges, where the system's back gesture would take the drag.
                modifier = Modifier.fillMaxWidth().systemGestureExclusion().padding(horizontal = Spacing.L)
                    .testTag("video-trim"),
            )
            Text(
                stringResource(R.string.attach_trim, clock(range.start.toLong()), clock(range.endInclusive.toLong())),
                Modifier.align(Alignment.CenterHorizontally),
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

/** A document picked: its name and size, sent as it is. */
@Composable
fun DocumentCard(item: Picked) {
    val context = LocalContext.current
    val facts = remember(item.uri) { documentFacts(context.contentResolver, item.uri) }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.M)) {
        Icon(painterResource(R.drawable.ic_document), null, Modifier.size(72.dp), tint = Color.White)
        Text(
            facts.name ?: stringResource(R.string.message_attachment),
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
        )
        facts.size?.let { Text(Formatter.formatShortFileSize(context, it), color = Color.LightGray) }
    }
}

/** A small picture of a picked item for the strip. */
@Composable
fun ItemThumb(item: Picked, modifier: Modifier) {
    val context = LocalContext.current
    val picture by produceState<Bitmap?>(null, item.uri, item.turns) {
        value = withContext(Dispatchers.IO) {
            when (item.kind) {
                PickedKind.IMAGE -> decodeUpright(context.contentResolver, item.uri, 160)
                PickedKind.VIDEO -> videoFrame(context, item.uri, 0)
                PickedKind.FILE -> null
            }
        }
    }
    val shown = picture
    if (shown == null) {
        Box(modifier.background(Color.DarkGray), contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_document), null, tint = Color.White)
        }
        return
    }
    Image(shown.asImageBitmap(), null, modifier, contentScale = ContentScale.Crop)
}
