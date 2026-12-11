package chat.buccanet.android.ui.attach

import android.content.ContentResolver
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import chat.buccanet.android.media.ImageEdit
import chat.buccanet.android.media.Trim
import chat.buccanet.android.media.rotated
import android.graphics.RectF

/** A quarter turn, in degrees. */
private const val QUARTER = 90

/** What a picked item is sent as. */
enum class PickedKind { IMAGE, VIDEO, FILE }

/**
 * One item the person picked, with what they set for it before sending: its caption, and for a photo its turns, crop
 * and drawing, for a video its trim. Each item is known by a stable id, so its caption stays with it as the person
 * moves between items.
 */
@Stable
class Picked(val id: Long, val uri: Uri, val kind: PickedKind) {
    var caption by mutableStateOf("")
    var turns by mutableStateOf(0)

    /** The part of the photo kept, as fractions of its width and height; null keeps it whole. */
    var crop by mutableStateOf<RectF?>(null)

    /** The drawing over the photo, at the size it was drawn on. */
    var drawing by mutableStateOf<Bitmap?>(null)
    var trim by mutableStateOf<Trim?>(null)

    fun edit() = ImageEdit(rotationQuarterTurns = turns, crop = crop, overlay = drawing)

    /** Turns the photo a quarter clockwise; its crop and drawing turn with it. */
    fun turn() {
        turns = (turns + 1) % 4
        crop = crop?.let { RectF(1f - it.bottom, it.left, 1f - it.top, it.right) }
        drawing = drawing?.rotated(QUARTER)
    }
}

/** The items being prepared for one room, and whether they go in HD. */
@Stable
class Picking {
    val items = mutableStateListOf<Picked>()
    var hd by mutableStateOf(false)
    var shown by mutableStateOf(0)
    private var next = 0L

    /** Adds items after those already picked; their kind comes from their type. */
    fun add(resolver: ContentResolver, uris: List<Uri>, documents: Boolean = false) {
        uris.forEach { uri -> items += Picked(next++, uri, kindOf(resolver, uri, documents)) }
    }

    /** Takes an item out; the others keep their captions and the one shown stays in range. */
    fun remove(item: Picked) {
        items.remove(item)
        shown = shown.coerceIn(0, (items.size - 1).coerceAtLeast(0))
    }

    private fun kindOf(resolver: ContentResolver, uri: Uri, documents: Boolean): PickedKind {
        if (documents) return PickedKind.FILE
        val mime = resolver.getType(uri).orEmpty()
        return when {
            mime.startsWith("video/") -> PickedKind.VIDEO
            mime.startsWith("image/") -> PickedKind.IMAGE
            else -> PickedKind.FILE
        }
    }
}
