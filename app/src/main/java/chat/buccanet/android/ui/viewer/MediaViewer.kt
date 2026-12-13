package chat.buccanet.android.ui.viewer

import chat.buccanet.android.ui.theme.Motion
import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import uniffi.buccanet_ffi.AttachmentKind
import uniffi.buccanet_ffi.AttachmentView
import uniffi.buccanet_ffi.ChatMessage

/** One photo or video of the room, with the message it belongs to. */
class ViewerItem(val message: ChatMessage, val attachment: AttachmentView)

/** How far a vertical drag carries the media before letting go closes the viewer, and how fast a fling closes it. */
private val CloseDistance = 120.dp
private const val CLOSE_VELOCITY = 2_000f

/** The viewer opens from 92% of its size while it fades in. */
private const val OPEN_FROM = 0.92f

/**
 * The room's photos and videos at full screen, from the one tapped. Photos zoom with two fingers or a double tap and
 * pan while zoomed; at fit, a sideways swipe goes to the next or previous medium and a vertical drag moves the medium
 * and fades the background, closing past a threshold and springing back short of it. The top bar names the author and
 * time, and offers Share and Save. What Save did shows in the viewer's own snackbar, since the screen's notices sit
 * under the viewer, and goes to [onNotice] as well for a caller that keeps it once the viewer closes.
 */
@Composable
fun MediaViewer(
    items: List<ViewerItem>,
    start: Int,
    picture: suspend (AttachmentView, longest: Int) -> Bitmap?,
    thumbnail: suspend (AttachmentView) -> Bitmap?,
    file: suspend (AttachmentView) -> File?,
    onNotice: (String) -> Unit,
    onClose: () -> Unit,
) {
    if (items.isEmpty()) return
    val source = remember(picture, thumbnail, file) { ViewerSource(picture, thumbnail, file) }
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        ViewerContent(items, start.coerceIn(0, items.lastIndex), source, onNotice, onClose)
    }
}

@Composable
private fun ViewerContent(
    items: List<ViewerItem>,
    start: Int,
    source: ViewerSource,
    onNotice: (String) -> Unit,
    onClose: () -> Unit,
) {
    val pager = rememberPagerState(initialPage = start) { items.size }
    val zooms = remember(items) { items.map { ZoomState() } }
    val drag = remember { Animatable(0f) }
    val opening = remember { Animatable(OPEN_FROM) }
    LaunchedEffect(Unit) { opening.animateTo(1f, tween(Motion.SCREEN_MS)) }
    val closeAt = with(LocalDensity.current) { CloseDistance.toPx() }
    val notices = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val notice = { words: String ->
        onNotice(words)
        scope.launch { notices.showSnackbar(words) }
        Unit
    }
    val fade = (1f - abs(drag.value) / (closeAt * 3f)).coerceIn(0f, 1f)
    val zoomed = zooms[pager.currentPage].zoomed
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = fade * opening.value)).testTag("media-viewer")
            .closingDrag(drag, closeAt, enabled = !zoomed, onClose),
    ) {
        HorizontalPager(
            pager,
            Modifier.fillMaxSize().offset { IntOffset(0, drag.value.roundToInt()) }
                .graphicsLayer {
                    scaleX = opening.value
                    scaleY = opening.value
                    alpha = opening.value
                },
            userScrollEnabled = !zoomed,
            key = { items[it].attachment.id },
        ) { page ->
            val item = items[page]
            val current = page == pager.settledPage
            if (item.attachment.kind == AttachmentKind.VIDEO) {
                VideoPage(item.attachment, source, current)
            } else {
                ImagePage(item.attachment, source, zooms[page], current)
            }
        }
        val shown = items[pager.currentPage]
        val bar = Modifier.align(Alignment.TopCenter).graphicsLayer { alpha = fade }
        ViewerBar(shown, page = pager.currentPage, count = items.size, source, notice, onClose, bar)
        SnackbarHost(notices, Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing))
    }
}

/**
 * A vertical drag on the medium at fit: it follows the finger, and letting go past [closeAt] or with a fling closes
 * the viewer; short of it the medium springs back.
 */
@Composable
private fun Modifier.closingDrag(
    drag: Animatable<Float, *>,
    closeAt: Float,
    enabled: Boolean,
    onClose: () -> Unit,
): Modifier {
    val scope = rememberCoroutineScope()
    val state = rememberDraggableState { delta -> scope.launch { drag.snapTo(drag.value + delta) } }
    return draggable(
        state,
        Orientation.Vertical,
        enabled = enabled,
        onDragStopped = { velocity ->
            if (abs(drag.value) > closeAt || abs(velocity) > CLOSE_VELOCITY) onClose() else drag.animateTo(0f, spring())
        },
    )
}
