package chat.buccanet.android.ui.conversation

import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import chat.buccanet.android.ui.theme.states
import chat.buccanet.android.ui.theme.Buccanet
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.Stable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import uniffi.buccanet_ffi.AttachmentView
import uniffi.buccanet_ffi.ChatMessage
import uniffi.buccanet_ffi.RsvpAnswer
import kotlin.math.roundToInt

/** How far a bubble moves right before letting go answers it, and how far it may follow the finger at most. */
private val ReplyThreshold = 56.dp
private val ReplyReach = 88.dp

/** Beyond the threshold the bubble follows the finger at this share of its move. */
private const val RESISTANCE = 0.3f

/** The stiffness of the spring that brings a swiped bubble back: at rest in about 250 ms. */
private const val RETURN_STIFFNESS = 800f

/** What the gestures on a message lead to; the conversation's [MessageInteraction] implements them. */
interface MessageHandlers {
    fun onPress(message: ChatMessage, bounds: Rect)
    fun onDoubleTap(message: ChatMessage)
    fun onSwipeReply(message: ChatMessage)
    fun onTap(message: ChatMessage): Boolean
    fun isSelected(message: ChatMessage): Boolean
    fun onRetry(message: ChatMessage)
    fun onDiscard(message: ChatMessage)
    fun onQuote(message: ChatMessage)
    fun onReactions(message: ChatMessage)
    fun onMention(deviceId: String)
    fun onMedia(message: ChatMessage, attachment: AttachmentView)
    fun onCancel(message: ChatMessage, attachment: AttachmentView)
    fun onResume(message: ChatMessage, attachment: AttachmentView)
    fun onVote(message: ChatMessage, choices: List<Int>)
    fun onPollDetails(message: ChatMessage)
    fun onClosePoll(message: ChatMessage)
    fun onRsvp(message: ChatMessage, answer: RsvpAnswer)
    fun onEditEvent(message: ChatMessage)
    fun onCancelEvent(message: ChatMessage)
    fun onAddShared(message: ChatMessage)
    fun onMessagePerson(personId: String)
}

/**
 * A message with its gestures. A long press opens its actions with a light tick, a double tap gives the first quick
 * reaction, and a swipe to the right past the threshold answers it, with one tick as it crosses. While messages are
 * being selected, a tap selects or leaves this one. TalkBack reads the message as one item, its author, text, time,
 * ticks and reactions, offers the menu as the long press action and Reply and the reactions as actions. A message
 * this phone could not read, and a line of what happened in the room, take no gesture.
 */
@Composable
fun MessageGestures(
    message: ChatMessage,
    handlers: MessageHandlers,
    highlighted: Boolean,
    content: @Composable () -> Unit,
) {
    if (message.unreadable || message.system != null) {
        content()
        return
    }
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val haptics = LocalHapticFeedback.current
    val label = stringResource(R.string.conversation_message_actions)
    val speech = messageSpeech(message)
    val speechActions = messageSpeechActions(message, handlers)
    val open = {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        handlers.onPress(message, bounds)
    }
    var pressed by remember { mutableStateOf(false) }
    val press = Modifier.longPressFirst(onPressed = { pressed = it }, onLongPress = open)
        .pointerInput(message.id) {
            detectTapGestures(
                onTap = { handlers.onTap(message) },
                onDoubleTap = { if (!handlers.onTap(message)) handlers.onDoubleTap(message) },
            )
        }
        .semantics {
            contentDescription = speech
            customActions = speechActions
            onLongClick(label) {
                open()
                true
            }
        }
    val states = Buccanet.states
    val marked = when {
        handlers.isSelected(message) || highlighted -> Modifier.background(states.selected)
        pressed -> Modifier.background(states.pressed)
        else -> Modifier
    }
    SwipeToReply(message, handlers, marked.testTag("message")) {
        Box(press.onGloballyPositioned { bounds = Rect(it.positionOnScreen(), it.size.toSize()) }) { content() }
    }
}

/**
 * The bubble follows a finger moving right, a reply arrow fading in behind it; past the threshold it resists, one tick
 * marks the crossing, and letting go there answers the message. The bubble springs back to its place as the finger
 * lifts, either way, and also when the gesture is cancelled or the swipe stops being allowed. A vertical move stays a
 * scroll, since the drag takes the gesture only once it is mostly horizontal.
 *
 * Each move sets the offset at once, in the drag's own call: a move applied later, in a coroutine of its own, could
 * land after the release and stop the spring back, which left the bubble where the finger lifted.
 */
@Composable
private fun SwipeToReply(
    message: ChatMessage,
    handlers: MessageHandlers,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val threshold = with(density) { ReplyThreshold.toPx() }
    val reach = with(density) { ReplyReach.toPx() }
    val haptics = LocalHapticFeedback.current
    val swipe = remember(message.id) { Swipe() }
    val state = rememberDraggableState { delta ->
        val raw = swipe.offset + if (swipe.offset > threshold) delta * RESISTANCE else delta
        val next = raw.coerceIn(0f, reach)
        val crossing = next >= threshold
        if (crossing && !swipe.crossed) haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
        swipe.crossed = crossing
        swipe.offset = next
    }
    val enabled = message.seq > 0UL && !message.deleted
    LaunchedEffect(swipe, enabled) { if (!enabled) swipe.springBack() }
    Box(
        modifier.draggable(
            state,
            Orientation.Horizontal,
            enabled = enabled,
            onDragStarted = { swipe.dragging = true },
            onDragStopped = {
                swipe.dragging = false
                if (swipe.crossed) handlers.onSwipeReply(message)
                swipe.crossed = false
                swipe.springBack()
            },
        ),
    ) {
        val shown = (swipe.offset / threshold).coerceIn(0f, 1f)
        Icon(
            painterResource(R.drawable.ic_reply),
            null,
            Modifier.align(Alignment.CenterStart).padding(start = 8.dp).size(24.dp).graphicsLayer { alpha = shown },
            tint = MaterialTheme.colorScheme.primary,
        )
        Box(Modifier.offset { IntOffset(swipe.offset.roundToInt(), 0) }.testTag("swipe-content")) { content() }
    }
}

/** Where a swiped bubble stands, and whether the finger is on it and past the threshold. */
@Stable
private class Swipe {
    var offset by mutableFloatStateOf(0f)
    var crossed = false
    var dragging = false

    /**
     * Brings the bubble back to rest in about 250 ms without passing it. A spring stopped before its end, by a
     * cancelled gesture or a coroutine that ends, puts the bubble at rest unless a new drag holds it.
     */
    suspend fun springBack() {
        try {
            animate(offset, 0f, animationSpec = ReturnSpring) { value, _ -> offset = value }
        } finally {
            if (!dragging) offset = 0f
        }
    }
}

/** A spring without bounce that settles in about 250 ms, as the bubble comes back. */
private val ReturnSpring = spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = RETURN_STIFFNESS)

/**
 * Opens the menu on a long press before the text under the finger sees the press, so holding a link opens the menu
 * and releasing it does not follow the link. A move past the touch slop leaves the gesture to scrolling. [onPressed]
 * follows the finger from the first contact to the release, the move or the long press, for the pressed state.
 */
private fun Modifier.longPressFirst(onPressed: (Boolean) -> Unit, onLongPress: () -> Unit): Modifier =
    pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            onPressed(true)
            val ended = try {
                withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) { awaitReleaseOrMove(down) }
            } finally {
                onPressed(false)
            }
            if (ended != null) return@awaitEachGesture
            onLongPress()
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                event.changes.forEach { it.consume() }
            } while (event.changes.any { it.pressed })
        }
    }

/** Waits until the finger lifts, moves past the touch slop, or something else takes the gesture. */
private suspend fun AwaitPointerEventScope.awaitReleaseOrMove(down: PointerInputChange) {
    var still = true
    while (still) {
        val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
        val moved = change != null && (change.position - down.position).getDistance() > viewConfiguration.touchSlop
        still = change != null && change.pressed && !change.isConsumed && !moved
    }
}

/** The text of one message with the system's selection handles, to copy a part of it. */
@Composable
fun SelectTextDialog(text: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.conversation_done)) } },
        title = { Text(stringResource(R.string.conversation_select_text)) },
        text = {
            SelectionContainer(Modifier.testTag("selectable-text")) {
                Text(text, style = MaterialTheme.typography.bodyLarge)
            }
        },
    )
}
