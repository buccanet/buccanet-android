package chat.buccanet.android.ui.viewer

import chat.buccanet.android.ui.theme.Motion
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** The most an image zooms in, and how far a double tap takes it. */
private const val MAX_SCALE = 5f
private const val DOUBLE_TAP_SCALE = 2.5f

/** How far the image moves when a zoom happens around a point other than the centre, as a pure function. */
fun zoomedOffset(offset: Offset, centroid: Offset, zoom: Float): Offset = centroid - (centroid - offset) * zoom

/** The furthest the image may move at [scale] in a frame of [size], so its edges never leave the frame's edges. */
fun clampedOffset(offset: Offset, scale: Float, size: Size): Offset {
    val maxX = ((scale - 1f) * size.width / 2f).coerceAtLeast(0f)
    val maxY = ((scale - 1f) * size.height / 2f).coerceAtLeast(0f)
    return Offset(offset.x.coerceIn(-maxX, maxX), offset.y.coerceIn(-maxY, maxY))
}

/**
 * The zoom of one image of the viewer: a scale from 1 (the whole image fits) and an offset from the centre. Zooming
 * keeps the point under the fingers in place, and the image never moves past its edges.
 */
@Stable
class ZoomState {
    private val scaleAnim = Animatable(1f)
    private val offsetX = Animatable(0f)
    private val offsetY = Animatable(0f)

    val scale: Float get() = scaleAnim.value
    val offset: Offset get() = Offset(offsetX.value, offsetY.value)

    /** True while the image is zoomed in; the pager and the drag to close wait for it to fit again. */
    val zoomed by derivedStateOf { scaleAnim.value > 1.01f }

    suspend fun transform(zoom: Float, pan: Offset, centroid: Offset, size: Size) {
        val next = (scale * zoom).coerceIn(1f, MAX_SCALE)
        val applied = next / scale
        val moved = clampedOffset(zoomedOffset(offset, centroid, applied) + pan, next, size)
        scaleAnim.snapTo(next)
        offsetX.snapTo(moved.x)
        offsetY.snapTo(moved.y)
    }

    /** A double tap zooms in at the tap, or back to fit when the image is zoomed. */
    suspend fun toggle(tap: Offset, size: Size) = coroutineScope {
        val target = if (zoomed) 1f else DOUBLE_TAP_SCALE
        val centroid = tap - Offset(size.width / 2f, size.height / 2f)
        val moved = if (target == 1f) {
            Offset.Zero
        } else {
            clampedOffset(zoomedOffset(offset, centroid, target / scale), target, size)
        }
        launch { scaleAnim.animateTo(target, tween(Motion.SCREEN_MS)) }
        launch { offsetX.animateTo(moved.x, tween(Motion.SCREEN_MS)) }
        launch { offsetY.animateTo(moved.y, tween(Motion.SCREEN_MS)) }
    }

    suspend fun reset() {
        scaleAnim.snapTo(1f)
        offsetX.snapTo(0f)
        offsetY.snapTo(0f)
    }
}

/** Draws the content at the zoom's scale and offset. */
fun Modifier.zoomed(state: ZoomState): Modifier = graphicsLayer {
    scaleX = state.scale
    scaleY = state.scale
    translationX = state.offset.x
    translationY = state.offset.y
}

/**
 * Pinch zooms around the fingers, and one finger pans while zoomed. At fit, one finger is left alone, so the pager
 * swipes between media and a vertical drag closes the viewer. A double tap zooms in or back.
 */
fun Modifier.zoomGestures(state: ZoomState, scope: CoroutineScope): Modifier = pointerInput(state) {
    detectTapGestures(onDoubleTap = { tap -> scope.launch { state.toggle(tap, size.toSizeF()) } })
}.pointerInput(state) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        do {
            val event = awaitPointerEvent()
            val fingers = event.changes.count { it.pressed }
            // The event that lifts the last finger has no centroid, which would put NaN in the offset.
            if (fingers >= 2 || (fingers == 1 && state.zoomed)) {
                val frame = size.toSizeF()
                val centroid = event.calculateCentroid() - Offset(frame.width / 2f, frame.height / 2f)
                val zoom = event.calculateZoom()
                val pan = event.calculatePan()
                scope.launch { state.transform(zoom, pan, centroid, frame) }
                event.changes.forEach { if (it.positionChanged()) it.consume() }
            }
        } while (event.changes.any { it.pressed })
    }
}

private fun androidx.compose.ui.unit.IntSize.toSizeF() = Size(width.toFloat(), height.toFloat())
