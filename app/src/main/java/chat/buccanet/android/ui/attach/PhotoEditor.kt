package chat.buccanet.android.ui.attach

import android.graphics.Bitmap
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import chat.buccanet.android.media.ImageEdit
import chat.buccanet.android.media.decodeUpright
import chat.buccanet.android.media.edited
import chat.buccanet.android.ui.theme.Spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The longest side of the photo the editor works on; the sent photo is made again from the original. */
private const val WORKING_SIDE = 1440

/** How close to a corner a finger takes it, and the smallest share of the photo a crop keeps. */
private val Grab = 32.dp
private const val SMALLEST_CROP = 0.1f

/**
 * A picked photo as it will be sent: turned and cropped, with its drawing over it. The original is never changed;
 * the editor works on a copy decoded near the screen's size. The crop and draw tools take the whole photo while open.
 */
@Composable
fun PhotoEditor(item: Picked, tool: Tool, onToolDone: () -> Unit) {
    val resolver = LocalContext.current.contentResolver
    val original by produceState<Bitmap?>(null, item.uri) {
        value = withContext(Dispatchers.IO) { decodeUpright(resolver, item.uri, WORKING_SIDE) }
    }
    val base = original ?: return
    when (tool) {
        Tool.CROP -> CropTool(base.edited(ImageEdit(item.turns)), item, onToolDone)
        Tool.DRAW -> DrawTool(edited(base, item, withDrawing = false), item, onToolDone)
        Tool.NONE -> Shown(edited(base, item, withDrawing = true))
    }
}

/** The working copy with the item's turns and crop, and its drawing when [withDrawing]. */
@Composable
private fun edited(base: Bitmap, item: Picked, withDrawing: Boolean): Bitmap {
    val drawing = item.drawing.takeIf { withDrawing }
    return remember(base, item.turns, item.crop, drawing) { base.edited(ImageEdit(item.turns, item.crop, drawing)) }
}

@Composable
private fun Shown(bitmap: Bitmap, modifier: Modifier = Modifier) {
    Image(
        bitmap.asImageBitmap(),
        null,
        modifier.fillMaxSize().testTag("composer-photo"),
        contentScale = ContentScale.Fit,
    )
}

/**
 * The crop: the turned photo with a frame whose corners follow the finger. Done keeps the framed part as fractions of
 * the photo, so the sent photo is cut exactly as shown.
 */
@Composable
private fun CropTool(turned: Bitmap, item: Picked, onDone: () -> Unit) {
    var frame by remember { mutableStateOf(item.crop ?: RectF(0f, 0f, 1f, 1f)) }
    var box by remember { mutableStateOf(IntSize.Zero) }
    val grab = with(LocalDensity.current) { Grab.toPx() }
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.align(Alignment.Center).padding(Spacing.L).onSizeChanged { box = it }) {
            Shown(turned)
            val fitted = fittedSize(turned, box)
            Canvas(
                Modifier.fillMaxSize().testTag("crop-frame").pointerInput(fitted) {
                    detectCorners(
                        fitted,
                        Offset((box.width - fitted.width) / 2f, (box.height - fitted.height) / 2f),
                        grab,
                    ) { frame = it(frame) }
                },
            ) { drawFrame(frame, fitted, Offset((size.width - fitted.width) / 2, (size.height - fitted.height) / 2)) }
        }
        ToolDone(Modifier.align(Alignment.BottomCenter), onCancel = onDone) {
            item.crop = frame.takeUnless { it.left <= 0f && it.top <= 0f && it.right >= 1f && it.bottom >= 1f }
            item.drawing = null
            onDone()
        }
    }
}

/** The size a bitmap takes when fitted into [box]. */
private fun fittedSize(bitmap: Bitmap, box: IntSize): Size {
    if (box.width == 0 || box.height == 0) return Size.Zero
    val scale = minOf(box.width / bitmap.width.toFloat(), box.height / bitmap.height.toFloat())
    return Size(bitmap.width * scale, bitmap.height * scale)
}

private fun DrawScope.drawFrame(frame: RectF, fitted: Size, origin: Offset) {
    val left = origin.x + frame.left * fitted.width
    val top = origin.y + frame.top * fitted.height
    val right = origin.x + frame.right * fitted.width
    val bottom = origin.y + frame.bottom * fitted.height
    val shade = Color.Black.copy(alpha = 0.5f)
    drawRect(shade, origin, Size(fitted.width, top - origin.y))
    drawRect(shade, Offset(origin.x, bottom), Size(fitted.width, origin.y + fitted.height - bottom))
    drawRect(shade, Offset(origin.x, top), Size(left - origin.x, bottom - top))
    drawRect(shade, Offset(right, top), Size(origin.x + fitted.width - right, bottom - top))
    drawRect(Color.White, Offset(left, top), Size(right - left, bottom - top), style = Stroke(2.dp.toPx()))
}

/** Moves the corner nearest the finger, keeping the frame inside the photo and at least a tenth of it. */
private suspend fun PointerInputScope.detectCorners(
    fitted: Size,
    origin: Offset,
    grab: Float,
    onMove: ((RectF) -> RectF) -> Unit,
) {
    detectDragGestures { change, drag ->
        change.consume()
        val x = (change.position.x - origin.x) / fitted.width
        val y = (change.position.y - origin.y) / fitted.height
        onMove { frame -> movedCorner(frame, x, y, drag.x / fitted.width, drag.y / fitted.height, grab / fitted.width) }
    }
}

/** The frame with the corner nearest (x, y) moved by (dx, dy), or the whole frame moved when the finger is inside. */
fun movedCorner(frame: RectF, x: Float, y: Float, dx: Float, dy: Float, reach: Float): RectF {
    val near = { a: Float, b: Float -> kotlin.math.abs(a - b) < maxOf(reach, 0.08f) }
    val moved = RectF(frame)
    val left = near(x, frame.left)
    val right = near(x, frame.right)
    val top = near(y, frame.top)
    val bottom = near(y, frame.bottom)
    if (!(left || right) || !(top || bottom)) {
        moved.offset(dx.coerceIn(-frame.left, 1f - frame.right), dy.coerceIn(-frame.top, 1f - frame.bottom))
        return moved
    }
    if (left) moved.left = (frame.left + dx).coerceIn(0f, frame.right - SMALLEST_CROP)
    if (right) moved.right = (frame.right + dx).coerceIn(frame.left + SMALLEST_CROP, 1f)
    if (top) moved.top = (frame.top + dy).coerceIn(0f, frame.bottom - SMALLEST_CROP)
    if (bottom) moved.bottom = (frame.bottom + dy).coerceIn(frame.top + SMALLEST_CROP, 1f)
    return moved
}
