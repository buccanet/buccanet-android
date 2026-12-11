package chat.buccanet.android.ui.conversation

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import chat.buccanet.android.MediaFiles
import chat.buccanet.android.R
import chat.buccanet.android.ui.attach.clock
import chat.buccanet.android.ui.theme.Spacing
import uniffi.buccanet_ffi.AttachmentKind
import uniffi.buccanet_ffi.AttachmentView
import uniffi.buccanet_ffi.ChatMessage
import uniffi.buccanet_ffi.TransferState

/** The attachments of the open room, for the bubbles to read thumbnails and pictures from. */
val LocalMediaFiles = staticCompositionLocalOf<MediaFiles?> { null }

/** The most cells an album shows; the last one counts the rest. */
private const val ALBUM_CELLS = 4

/** The width of a picture's bubble, and the bounds of its proportions. */
private val PictureWidth = 240.dp
private const val TALLEST = 0.6f
private const val WIDEST = 2f

/** The pictures of a message: photos and videos. */
private fun AttachmentView.visual() = kind == AttachmentKind.IMAGE || kind == AttachmentKind.VIDEO

/**
 * A message's attachments, above its caption: one picture in its own proportions, several as an album, then the
 * files. The space a picture takes is known from its width and height before any byte arrives.
 */
@Composable
fun MessageAttachments(message: ChatMessage, ink: BubbleInk, handlers: MessageHandlers) {
    if (message.attachments.isEmpty()) return
    val visual = message.attachments.filter { it.visual() }
    if (visual.size ==
        1
    ) {
        Picture(
            message,
            visual.single(),
            Modifier.width(PictureWidth).aspectRatio(ratio(visual.single())),
            handlers,
        )
    }
    if (visual.size > 1) Album(message, visual, handlers)
    message.attachments.filter { it.kind == AttachmentKind.FILE || it.kind == AttachmentKind.AUDIO }.forEach {
        FileRow(message, it, ink, handlers)
    }
}

/** A picture's width over its height, kept within bounds so a panorama or a long screenshot stays readable. */
fun ratio(attachment: AttachmentView): Float {
    val width = attachment.width?.toFloat() ?: return 1f
    val height = attachment.height?.toFloat()?.takeIf { it > 0f } ?: return 1f
    return (width / height).coerceIn(TALLEST, WIDEST)
}

@Composable
private fun Album(message: ChatMessage, pictures: List<AttachmentView>, handlers: MessageHandlers) {
    val shown = pictures.take(ALBUM_CELLS)
    val more = pictures.size - shown.size
    Column(Modifier.width(PictureWidth), verticalArrangement = Arrangement.spacedBy(Spacing.XXS)) {
        shown.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.XXS)) {
                row.forEach { picture ->
                    val last = picture == shown.last() && more > 0
                    Box(Modifier.weight(1f).aspectRatio(1f)) {
                        Picture(message, picture, Modifier.fillMaxSize(), handlers)
                        if (last) MoreCell(more)
                    }
                }
            }
        }
    }
}

@Composable
private fun MoreCell(more: Int) {
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)).testTag("album-more"),
        contentAlignment = Alignment.Center,
    ) {
        Text("+$more", color = Color.White, style = MaterialTheme.typography.headlineSmall)
    }
}

/**
 * One photo or video: its thumbnail at once, then the picture once the phone holds it, with the transfer's ring while
 * bytes move and Retry when they stopped. A video shows its length and a play mark. A tap opens the viewer.
 */
@Composable
private fun Picture(message: ChatMessage, attachment: AttachmentView, modifier: Modifier, handlers: MessageHandlers) {
    val media = LocalMediaFiles.current
    val ready = attachment.state == TransferState.READY
    val picture by produceState<Bitmap?>(null, attachment.id, ready) {
        value = media?.thumbnail(attachment)
        if (ready &&
            attachment.kind == AttachmentKind.IMAGE
        ) {
            media?.picture(attachment, PICTURE_SIDE)?.let { value = it }
        }
    }
    val label =
        stringResource(
            if (attachment.kind == AttachmentKind.VIDEO) R.string.attachment_video else R.string.attachment_photo,
        )
    Box(
        modifier.clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(enabled = ready) { handlers.onMedia(message, attachment) }
            .semantics { contentDescription = label }.testTag("attachment-picture"),
        contentAlignment = Alignment.Center,
    ) {
        picture?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        if (attachment.kind == AttachmentKind.VIDEO) VideoMarks(attachment, ready)
        Transfer(message, attachment, handlers)
    }
}

/** The longest side a picture is decoded to in a bubble. */
private const val PICTURE_SIDE = 720

@Composable
private fun VideoMarks(attachment: AttachmentView, ready: Boolean) {
    if (ready) {
        Icon(
            painterResource(R.drawable.ic_play),
            null,
            Modifier.size(48.dp).background(Color.Black.copy(alpha = 0.4f), CircleShape).padding(Spacing.S),
            tint = Color.White,
        )
    }
    val length = attachment.durationMs ?: return
    Box(Modifier.fillMaxSize().padding(Spacing.S), contentAlignment = Alignment.BottomStart) {
        Text(
            clock(length.toLong()),
            Modifier.background(Color.Black.copy(alpha = 0.5f), MaterialTheme.shapes.small).padding(
                horizontal = Spacing.XS,
            ),
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

/**
 * How far an attachment's bytes got: a ring from the chunks done, with a cross that stops an upload; a retry mark once
 * a transfer failed. Nothing shows once the attachment is ready.
 */
@Composable
fun Transfer(message: ChatMessage, attachment: AttachmentView, handlers: MessageHandlers) {
    when (attachment.state) {
        TransferState.READY -> Unit

        TransferState.FAILED -> Icon(
            painterResource(R.drawable.ic_retry),
            stringResource(R.string.attachment_retry),
            Modifier.size(48.dp).background(Color.Black.copy(alpha = 0.5f), CircleShape).clickable {
                handlers.onResume(message, attachment)
            }
                .padding(Spacing.M).testTag("attachment-retry"),
            tint = Color.White,
        )

        TransferState.UPLOADING, TransferState.DOWNLOADING -> Box(contentAlignment = Alignment.Center) {
            val share = if (attachment.total > 0u) attachment.done.toFloat() / attachment.total.toFloat() else 0f
            CircularProgressIndicator(
                progress = { share },
                modifier = Modifier.size(48.dp).background(Color.Black.copy(alpha = 0.4f), CircleShape).testTag(
                    "attachment-progress",
                ),
                color = Color.White,
                strokeWidth = 3.dp,
            )
            if (attachment.state == TransferState.UPLOADING) {
                Icon(
                    painterResource(R.drawable.ic_close),
                    stringResource(R.string.attachment_cancel),
                    Modifier.size(24.dp).clickable { handlers.onCancel(message, attachment) }.testTag(
                        "attachment-cancel",
                    ),
                    tint = Color.White,
                )
            }
        }
    }
}

/** A document: its kind's icon, its name with the extension kept, its size, and its transfer. A tap opens it. */
@Composable
private fun FileRow(message: ChatMessage, attachment: AttachmentView, ink: BubbleInk, handlers: MessageHandlers) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val ready = attachment.state == TransferState.READY
    Row(
        Modifier.fillMaxWidth().clickable(enabled = ready) {
            handlers.onMedia(message, attachment)
        }.padding(vertical = Spacing.XS)
            .testTag("attachment-file"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.S),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_document), null, Modifier.size(40.dp), tint = ink.accent)
            Transfer(message, attachment, handlers)
        }
        Column(Modifier.weight(1f, fill = false)) {
            Text(
                fileName(attachment.name ?: stringResource(R.string.message_attachment)),
                color = ink.text,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
            )
            Text(
                android.text.format.Formatter.formatShortFileSize(context, attachment.size.toLong()),
                color = ink.meta,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

/** A long file name cut in its middle, so its extension stays. */
fun fileName(name: String, longest: Int = 28): String {
    if (name.length <= longest) return name
    val dot = name.lastIndexOf('.').takeIf { it > 0 && name.length - it <= 6 } ?: name.length
    val tail = name.substring(dot)
    val head = name.substring(0, (longest - tail.length - 1).coerceAtLeast(1))
    return "$head…$tail"
}
