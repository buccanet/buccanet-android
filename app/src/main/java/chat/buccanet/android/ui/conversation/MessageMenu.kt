package chat.buccanet.android.ui.conversation

import chat.buccanet.android.ui.theme.Motion
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.ui.theme.Spacing
import kotlinx.coroutines.launch
import uniffi.buccanet_ffi.ChatMessage
import uniffi.buccanet_ffi.MessageActions

/** The six reactions a long press offers first; double tap gives the first one. */
val QuickReactions = listOf("👍", "❤️", "😂", "😮", "😢", "🙏")

/** One emoji of the reaction bar takes a full touch target, so a neighbour is never hit by accident. */
private val EmojiCell = 44.dp

/** The drawn size of a quick reaction's emoji. */
private val EmojiGlyph = 26.dp

/** The pop of an emoji as the person picks it. */
private const val PICKED_SCALE = 1.3f

/**
 * What a message's menu offers, in the order the menu lists them. Destructive and reporting actions come last,
 * apart from the others.
 */
enum class MessageAction(
    @param:StringRes val label: Int,
    @param:DrawableRes val icon: Int,
    val apart: Boolean = false,
) {
    REPLY(R.string.message_reply, R.drawable.ic_reply),
    REPLY_PRIVATELY(R.string.message_reply_privately, R.drawable.ic_reply),
    COPY(R.string.message_copy, R.drawable.ic_copy),
    FORWARD(R.string.message_forward, R.drawable.ic_forward),
    STAR(R.string.message_star, R.drawable.ic_star_border),
    UNSTAR(R.string.message_unstar, R.drawable.ic_star),
    PIN(R.string.message_pin, R.drawable.ic_pin),
    UNPIN(R.string.message_unpin, R.drawable.ic_pin),
    EDIT(R.string.message_edit, R.drawable.ic_edit),
    INFO(R.string.message_info, R.drawable.ic_info),
    SELECT(R.string.message_select, R.drawable.ic_select),
    SELECT_TEXT(R.string.message_select_text, R.drawable.ic_text_select),
    DELETE(R.string.message_delete, R.drawable.ic_delete, apart = true),
    REPORT(R.string.message_report, R.drawable.ic_flag, apart = true),
}

/**
 * Whether Forward is offered: the core allows it now, or allows it once this device holds the message's attachments,
 * which the forward sheet then says.
 */
fun MessageActions?.offersForward(): Boolean = this?.forward == true || this?.forwardNeedsDownload == true

/** The actions a message offers now, from what the core allows on it. A message the core said nothing about copies. */
fun offered(message: ChatMessage, allowed: MessageActions?): List<MessageAction> = buildList {
    val text = message.text.isNotBlank() && !message.deleted
    if (allowed?.reply == true) add(MessageAction.REPLY)
    if (allowed?.replyPrivately == true) add(MessageAction.REPLY_PRIVATELY)
    if (text && allowed?.copy != false) add(MessageAction.COPY)
    if (allowed.offersForward()) add(MessageAction.FORWARD)
    if (!message.deleted && message.seq > 0UL) add(if (message.starred) MessageAction.UNSTAR else MessageAction.STAR)
    if (allowed?.pin == true) add(if (message.pinned) MessageAction.UNPIN else MessageAction.PIN)
    if (allowed?.edit == true) add(MessageAction.EDIT)
    if (message.own && message.seq > 0UL && !message.deleted) add(MessageAction.INFO)
    if (message.seq > 0UL) add(MessageAction.SELECT)
    if (text) add(MessageAction.SELECT_TEXT)
    if (message.seq > 0UL) add(MessageAction.DELETE)
    if (!message.own && message.seq > 0UL) add(MessageAction.REPORT)
}

/**
 * The quick reactions and the way to every emoji. The person's current reaction stands out; a tap pops the emoji with
 * a light tick before the bar closes.
 */
@Composable
fun ReactionBar(mine: String?, onReact: (String) -> Unit, onMore: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = CircleShape, color = colors.surfaceContainerHigh, shadowElevation = 6.dp) {
        Row(
            Modifier.padding(horizontal = Spacing.XS).testTag("reaction-bar"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            QuickReactions.forEach { emoji -> QuickEmoji(emoji, emoji == mine, onReact) }
            IconButton(onClick = onMore, modifier = Modifier.testTag("reaction-more")) {
                Icon(painterResource(R.drawable.ic_add_reaction), stringResource(R.string.message_more_reactions))
            }
        }
    }
}

@Composable
private fun QuickEmoji(emoji: String, mine: Boolean, onReact: (String) -> Unit) {
    val haptics = LocalHapticFeedback.current
    val pop = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val chosen = if (mine) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
    val label = stringResource(if (mine) R.string.message_reaction_remove else R.string.message_reaction_add, emoji)
    Box(
        Modifier.size(EmojiCell).background(chosen, CircleShape)
            .clickable(role = Role.Button) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                scope.launch {
                    pop.animateTo(PICKED_SCALE, tween(Motion.MICRO_MS / 2))
                    pop.animateTo(1f, tween(Motion.MICRO_MS / 2))
                    onReact(emoji)
                }
            }
            .semantics { contentDescription = label }
            .testTag("react-$emoji"),
        contentAlignment = Alignment.Center,
    ) {
        // The emoji keep their size at every text size, so the six of them always fit the bar.
        val size = with(LocalDensity.current) { EmojiGlyph.toSp() }
        Text(emoji, Modifier.scale(pop.value), fontSize = size)
    }
}

/** The message's actions as a short card of icon rows, destructive ones apart under a rule. */
@Composable
fun ActionCard(actions: List<MessageAction>, onAction: (MessageAction) -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 6.dp,
    ) {
        Column(Modifier.width(IntrinsicSize.Max).verticalScroll(rememberScrollState()).padding(vertical = Spacing.XS)) {
            val (kept, apart) = actions.partition { !it.apart }
            kept.forEach { ActionRow(it, onAction) }
            if (kept.isNotEmpty() && apart.isNotEmpty()) HorizontalDivider(Modifier.padding(vertical = Spacing.XS))
            apart.forEach { ActionRow(it, onAction) }
        }
    }
}

@Composable
private fun ActionRow(action: MessageAction, onAction: (MessageAction) -> Unit) {
    val ink = if (action ==
        MessageAction.DELETE
    ) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Row(
        Modifier.clickable { onAction(action) }.padding(horizontal = Spacing.L, vertical = Spacing.M)
            .testTag("action-${action.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.L),
    ) {
        Icon(painterResource(action.icon), null, tint = ink)
        Text(stringResource(action.label), style = MaterialTheme.typography.bodyLarge, color = ink)
    }
}
