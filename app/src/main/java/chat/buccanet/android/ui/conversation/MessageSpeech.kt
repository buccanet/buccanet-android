package chat.buccanet.android.ui.conversation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import chat.buccanet.android.R
import chat.buccanet.android.ui.clockTime
import chat.buccanet.android.ui.previewText
import chat.buccanet.android.ui.rememberDateWords
import java.time.ZoneId
import uniffi.buccanet_ffi.ChatMessage
import uniffi.buccanet_ffi.Delivery

/**
 * What a screen reader says of a message as one item: who wrote it, what it says or carries, when, how far it went
 * for the person's own, and its reactions. The bubble's parts stay reachable one by one after it.
 */
@Composable
fun messageSpeech(message: ChatMessage): String {
    val zone = remember { ZoneId.systemDefault() }
    val author = if (message.own) stringResource(R.string.a11y_you) else message.authorName
    val time = clockTime(message.at, zone, rememberDateWords())
    val parts = mutableListOf(author, previewText(message), time)
    if (message.own) deliveryWords(message.delivery)?.let(parts::add)
    if (message.editedAt != null) parts += stringResource(R.string.message_edited)
    message.reactions.forEach { reaction ->
        val count = reaction.count.toInt()
        parts += pluralStringResource(R.plurals.a11y_reaction, count, reaction.emoji, count)
    }
    return parts.joinToString(". ")
}

@Composable
private fun deliveryWords(delivery: Delivery?): String? = when (delivery) {
    Delivery.READ -> stringResource(R.string.a11y_read)
    Delivery.DELIVERED -> stringResource(R.string.a11y_delivered)
    Delivery.SENT -> stringResource(R.string.a11y_sent)
    else -> null
}

/** The actions a screen reader offers on a message besides its menu: Reply, and the reactions when it has some. */
@Composable
fun messageSpeechActions(message: ChatMessage, handlers: MessageHandlers): List<CustomAccessibilityAction> {
    val reply = stringResource(R.string.message_reply)
    val reactions = stringResource(R.string.a11y_see_reactions)
    return buildList {
        if (!message.deleted && message.seq > 0UL) {
            add(CustomAccessibilityAction(reply) { handlers.onSwipeReply(message).let { true } })
        }
        if (message.reactions.isNotEmpty()) {
            add(CustomAccessibilityAction(reactions) { handlers.onReactions(message).let { true } })
        }
    }
}
