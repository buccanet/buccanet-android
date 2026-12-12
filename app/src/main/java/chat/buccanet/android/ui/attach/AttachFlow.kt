package chat.buccanet.android.ui.attach

import uniffi.buccanet_ffi.attachmentMaxBytes
import chat.buccanet.android.media.documentFacts
import android.text.format.Formatter
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.media.VideoTooLargeException
import chat.buccanet.android.media.prepareFile
import chat.buccanet.android.media.prepareImage
import chat.buccanet.android.media.prepareVideo
import uniffi.buccanet_ffi.AttachmentDraft

/** One message to send: its caption and the attachments it carries. */
class Outgoing(val caption: String, val items: List<Picked>)

/**
 * The items of a send: one message for them all under the first caption when only that one has words, as an album,
 * and one message per item when several items carry their own caption, so each caption stays with its item.
 */
fun grouped(items: List<Picked>): List<Outgoing> {
    val captioned = items.count { it.caption.isNotBlank() }
    val first = items.firstOrNull()?.caption.orEmpty()
    return if (captioned <= 1 && (captioned == 0 || first.isNotBlank())) {
        listOf(Outgoing(first.trim(), items))
    } else {
        items.map { Outgoing(it.caption.trim(), listOf(it)) }
    }
}

/**
 * What the person attaches in one room, from the attach sheet to the send: the items picked, then their preparation
 * off the main thread, each photo compressed, each video made H.264 within the core's attachment limit, each document
 * as it is.
 */
@Stable
class AttachFlow(private val session: Session, private val context: Context, private val roomId: String) {
    var picking by mutableStateOf<Picking?>(null)
        private set
    var sending by mutableStateOf(false)
        private set
    var choosing by mutableStateOf(false)

    /**
     * Takes what the person picked. A file sent as it is, over the core's attachment limit, is turned away before any
     * preparation with a word on the limit.
     */
    fun picked(uris: List<Uri>, documents: Boolean) {
        val current = picking ?: Picking()
        val resolver = context.contentResolver
        current.add(resolver, uris, documents)
        val limit = attachmentMaxBytes().toLong()
        val over =
            current.items.filter { it.kind == PickedKind.FILE && (documentFacts(resolver, it.uri).size ?: 0) > limit }
        over.forEach(current::remove)
        over.firstOrNull()?.let { first ->
            val name = documentFacts(resolver, first.uri).name ?: context.getString(R.string.message_attachment)
            session.notify(R.string.attach_file_too_large, name, Formatter.formatShortFileSize(context, limit))
        }
        picking = current.takeIf { it.items.isNotEmpty() }
    }

    fun close() {
        if (!sending) picking = null
    }

    /** Prepares and sends every item, answering [replyTo] with the first message when it names one. */
    fun send(replyTo: String?) {
        val current = picking ?: return
        sending = true
        session.launch {
            runCatching {
                grouped(current.items).forEachIndexed { index, outgoing ->
                    val drafts = outgoing.items.mapNotNull { prepare(it, current.hd) }
                    if (drafts.isNotEmpty()) {
                        session.media.send(
                            roomId,
                            outgoing.caption,
                            drafts,
                            replyTo.takeIf { index == 0 },
                        )
                    }
                }
            }.onFailure { error ->
                if (error is VideoTooLargeException) {
                    session.notify(R.string.attach_video_too_large)
                } else {
                    session.fail(
                        error,
                    )
                }
            }
            sending = false
            picking = null
        }
    }

    private suspend fun prepare(item: Picked, hd: Boolean): AttachmentDraft? = when (item.kind) {
        PickedKind.IMAGE -> prepareImage(context.contentResolver, item.uri, item.edit(), hd)
        PickedKind.VIDEO -> prepareVideo(context, item.uri, item.trim, hd)
        PickedKind.FILE -> prepareFile(context.contentResolver, item.uri)
    }
}

@Composable
fun rememberAttachFlow(session: Session, roomId: String): AttachFlow {
    val context = LocalContext.current.applicationContext
    return remember(roomId) { AttachFlow(session, context, roomId) }
}
