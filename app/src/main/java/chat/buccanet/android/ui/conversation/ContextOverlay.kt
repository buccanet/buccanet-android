package chat.buccanet.android.ui.conversation

import androidx.compose.ui.input.pointer.PointerEventPass
import chat.buccanet.android.ui.theme.Motion
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import chat.buccanet.android.ui.theme.Spacing
import uniffi.buccanet_ffi.ChatMessage
import uniffi.buccanet_ffi.MessageActions

/** How much the conversation dims behind a message whose actions are open. */
private const val SCRIM_ALPHA = 0.32f

/** The scale the reaction bar and the actions grow from as they appear. */
private const val ENTER_SCALE = 0.85f

/** A message whose actions are open: where its bubble sits on the screen, and what the core allows on it. */
class ContextTarget(val message: ChatMessage, val bounds: Rect, val actions: MessageActions?)

/** The overlay fills the window from its top left corner, whatever its anchor. */
private object FullWindow : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ) = IntOffset.Zero
}

/**
 * The actions of one message over the conversation, while [target] names it. The conversation dims, the pressed
 * bubble keeps its place and its colours, the reaction bar sits above it or under it where there is room, and the
 * actions take the other side. Back or a tap outside closes it, and the tap goes no further. Opening and closing are
 * one animation that runs from where it stands: closing right after opening shrinks back from the size reached. While
 * it closes the overlay takes no tap and gives the keyboard and Back back to the conversation.
 */
@Composable
fun ContextOverlay(
    target: ContextTarget?,
    onDismiss: () -> Unit,
    bar: @Composable (ContextTarget) -> Unit,
    card: @Composable (ContextTarget) -> Unit,
) {
    val appear = remember { Animatable(0f) }
    var closing by remember { mutableStateOf<ContextTarget?>(null) }
    LaunchedEffect(target) {
        if (target != null) {
            closing = target
            appear.animateTo(1f, tween(Motion.CONTEXT_MS))
        } else {
            appear.animateTo(0f, tween(Motion.CONTEXT_MS))
            closing = null
        }
    }
    val shown = target ?: closing ?: return
    var origin by remember { mutableStateOf<Offset?>(null) }
    Popup(
        popupPositionProvider = FullWindow,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = target != null),
    ) {
        // The popup's window may start below the status bar, so the bubble's place on screen is moved into it.
        val place = Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionOnScreen() }
        Box(place.then(if (target == null) Modifier.takeNoTap() else Modifier).testTag("message-context")) {
            val start = origin ?: return@Box
            val bounds = shown.bounds.translate(-start)
            Scrim(bounds, appear.value, onDismiss)
            val grow = Modifier.graphicsLayer {
                val scale = ENTER_SCALE + (1 - ENTER_SCALE) * appear.value
                scaleX = scale
                scaleY = scale
                alpha = appear.value
            }
            ContextLayout(Placing(bounds, shown.message.own), Modifier.then(grow), { bar(shown) }, { card(shown) })
        }
    }
}

/** Swallows every touch before the content sees it, for an overlay on its way out. */
private fun Modifier.takeNoTap(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
    }
}

/** The dimmed conversation with a window where the pressed bubble shows as it is. */
@Composable
private fun Scrim(hole: Rect, amount: Float, onDismiss: () -> Unit) {
    Canvas(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { onDismiss() } }) {
        val radius = Spacing.L.toPx()
        val path = Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(Rect(0f, 0f, size.width, size.height))
            addRoundRect(RoundRect(hole, CornerRadius(radius)))
        }
        drawPath(path, Color.Black.copy(alpha = SCRIM_ALPHA * amount))
    }
}

/** Where the message sits, and whether it is the person's own, which the bar and the card line up with. */
private class Placing(val bounds: Rect, val end: Boolean)

/**
 * Places the reaction bar and the actions around the bubble, kept on screen: the bar above the bubble when it fits
 * there and the actions under it, or the other way round near the top. A bubble taller than the screen leaves both
 * at the bottom.
 */
@Composable
private fun ContextLayout(
    placing: Placing,
    modifier: Modifier,
    bar: @Composable () -> Unit,
    card: @Composable () -> Unit,
) {
    val bounds = placing.bounds
    Layout({
        Box { bar() }
        Box { card() }
    }, modifier.fillMaxSize()) { (barPart, cardPart), constraints ->
        val margin = Spacing.S.roundToPx()
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val barPlaced = barPart.measure(Constraints(maxWidth = width - 2 * margin, maxHeight = height))
        // The card scrolls when it would not fit beside the bar, as at the largest text sizes.
        val room = (height - barPlaced.height - 3 * margin).coerceAtLeast(0)
        val cardPlaced = cardPart.measure(Constraints(maxWidth = width - 2 * margin, maxHeight = room))
        val placement = arrange(bounds, barPlaced.height, cardPlaced.height, height, margin)
        layout(width, height) {
            val side = { w: Int ->
                val start = if (placing.end) bounds.right.toInt() - w else bounds.left.toInt()
                start.coerceIn(margin, (width - w - margin).coerceAtLeast(margin))
            }
            barPlaced.place(side(barPlaced.width), placement.first)
            cardPlaced.place(side(cardPlaced.width), placement.second)
        }
    }
}

/** The tops of the bar and the card for a bubble at [bounds] in a window [height] high. */
internal fun arrange(bounds: Rect, bar: Int, card: Int, height: Int, margin: Int): Pair<Int, Int> {
    val top = bounds.top.toInt()
    val bottom = bounds.bottom.toInt()
    val above = top - bar - margin
    val below = bottom + margin
    return when {
        above >= margin && below + card <= height - margin -> above to below

        above - card - margin >= margin -> above to (above - card - margin)

        below + bar + margin + card <= height - margin -> below to (below + bar + margin)

        else -> {
            val cardTop = (height - margin - card).coerceAtLeast(margin)
            (cardTop - bar - margin).coerceAtLeast(margin) to cardTop
        }
    }
}
