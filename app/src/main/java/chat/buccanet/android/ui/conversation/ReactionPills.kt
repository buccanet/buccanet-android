package chat.buccanet.android.ui.conversation

import androidx.compose.ui.unit.IntOffset
import chat.buccanet.android.ui.theme.Motion
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.ui.theme.Spacing
import uniffi.buccanet_ffi.ReactionCount

/** The most emoji a bubble shows; the rest count in a last pill and the details sheet lists them all. */
private const val SHOWN_EMOJI = 4

/** Pills grow from 85% of their size. */
private const val PILL_FROM = 0.85f

/** Digits of one width, so a count going from 9 to 10 widens its pill by one digit and nothing else. */
private val TabularDigits = TextStyle(fontFeatureSettings = "tnum")

/**
 * The reactions under a bubble, one pill per emoji in the order each first appeared, the person's own highlighted.
 * A pill grows in and shrinks out; its count rolls to the new number. A tap opens who reacted.
 */
@Composable
fun ReactionPills(reactions: List<ReactionCount>, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val pills = rememberPills(reactions.take(SHOWN_EMOJI))
    val more = reactions.drop(SHOWN_EMOJI).sumOf { it.count.toInt() }
    if (pills.isEmpty() && more == 0) return
    Row(modifier.testTag("reactions"), horizontalArrangement = Arrangement.spacedBy(Spacing.XS)) {
        pills.forEach { pill -> key(pill.reaction.emoji) { Pill(pill.reaction, pill.shown, onOpen) } }
        if (more > 0) Pill(ReactionCount("+", more.toUInt(), mine = false), remember { visibleNow() }, onOpen)
    }
}

/** A pill on screen: the reaction it last showed, and whether it is coming in or going out. */
private class ShownPill(var reaction: ReactionCount, val shown: MutableTransitionState<Boolean>)

private fun visibleNow() = MutableTransitionState(false).apply { targetState = true }

/**
 * The pills to draw: the current reactions in their order, and for a moment those that just went, so each shrinks out
 * in its place before the row closes over it.
 */
@Composable
private fun rememberPills(current: List<ReactionCount>): List<ShownPill> {
    val pills = remember { mutableStateListOf<ShownPill>() }
    val emojis = current.map { it.emoji }
    current.forEachIndexed { index, reaction ->
        val known = pills.firstOrNull { it.reaction.emoji == reaction.emoji }
        if (known == null) {
            pills.add(index.coerceAtMost(pills.size), ShownPill(reaction, visibleNow()))
        } else {
            known.reaction = reaction
            known.shown.targetState = true
        }
    }
    pills.filter { it.reaction.emoji !in emojis }.forEach { it.shown.targetState = false }
    pills.removeAll { !it.shown.targetState && it.shown.isIdle && !it.shown.currentState }
    return pills
}

@Composable
private fun Pill(reaction: ReactionCount, appear: MutableTransitionState<Boolean>, onOpen: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val count = reaction.count.toInt()
    val label = pluralStringResource(R.plurals.message_reaction_count, count, reaction.emoji, count)
    AnimatedVisibility(
        appear,
        enter = scaleIn(tween(Motion.MICRO_MS), initialScale = PILL_FROM) + fadeIn(tween(Motion.MICRO_MS)),
        exit = scaleOut(tween(Motion.MICRO_MS), targetScale = PILL_FROM) + fadeOut(tween(Motion.MICRO_MS)),
    ) {
        Surface(
            onClick = onOpen,
            shape = CircleShape,
            color = if (reaction.mine) colors.primaryContainer else colors.surfaceContainerHighest,
            border = BorderStroke(1.dp, colors.background),
            modifier = Modifier.semantics { contentDescription = label }.testTag("reaction-${reaction.emoji}"),
        ) {
            Row(
                Modifier.padding(horizontal = Spacing.S, vertical = Spacing.XXS),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.XS),
            ) {
                if (reaction.emoji != "+") Text(reaction.emoji, style = MaterialTheme.typography.bodyMedium)
                RollingCount(count, reaction.emoji == "+")
            }
        }
    }
}

@Composable
private fun RollingCount(count: Int, more: Boolean) {
    AnimatedContent(
        count,
        transitionSpec = {
            val up = targetState > initialState
            val quick = tween<IntOffset>(Motion.MICRO_MS)
            val fade = tween<Float>(Motion.MICRO_MS)
            (slideInVertically(quick) { if (up) it else -it } + fadeIn(fade))
                .togetherWith(slideOutVertically(quick) { if (up) -it else it } + fadeOut(fade))
        },
        label = "reaction count",
    ) { shown ->
        val text = if (more) "+$shown" else "$shown"
        Text(text, style = MaterialTheme.typography.labelMedium.merge(TabularDigits))
    }
}
