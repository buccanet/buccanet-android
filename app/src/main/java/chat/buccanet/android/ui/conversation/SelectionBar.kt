package chat.buccanet.android.ui.conversation

import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.tween
import chat.buccanet.android.ui.theme.Motion
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.ui.theme.Spacing
import kotlinx.coroutines.delay
import uniffi.buccanet_ffi.Quote

/**
 * The header while messages are selected: how many, then Copy, Forward, Star and Delete. Each action shows only when
 * it applies to the selection: Forward when a selected message may be forwarded, Copy when one has text.
 */
@Composable
fun SelectionBar(interaction: MessageInteraction) {
    val selection = interaction.selection
    val count = selection.size
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(
            Modifier.fillMaxWidth().windowInsetsPadding(TopAppBarDefaults.windowInsets)
                .padding(horizontal = Spacing.XS, vertical = Spacing.S).testTag("selection-bar"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = interaction::clearSelection, modifier = Modifier.testTag("selection-close")) {
                Icon(painterResource(R.drawable.ic_close), stringResource(R.string.selection_close))
            }
            Text(
                pluralStringResource(R.plurals.selection_count, count, count),
                Modifier.weight(1f).testTag("selection-count"),
                style = MaterialTheme.typography.titleMedium,
            )
            val texts = selection.any { it.message.text.isNotBlank() && !it.message.deleted }
            if (texts) {
                BarAction(
                    R.drawable.ic_copy,
                    R.string.message_copy,
                    "selection-copy",
                    interaction::copySelection,
                )
            }
            if (selection.any { it.actions.offersForward() }) {
                BarAction(
                    R.drawable.ic_forward,
                    R.string.message_forward,
                    "selection-forward",
                    interaction::forwardSelection,
                )
            }
            BarAction(R.drawable.ic_star_border, R.string.message_star, "selection-star", interaction::starSelection)
            BarAction(R.drawable.ic_delete, R.string.message_delete, "selection-delete", interaction::deleteSelection)
        }
    }
}

@Composable
private fun BarAction(@DrawableRes icon: Int, @StringRes label: Int, tag: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.testTag(tag)) {
        Icon(painterResource(icon), stringResource(label))
    }
}

/** How long each pin shows in the bar before the next one takes its place. */
private const val PIN_CYCLE_MS = 5_000L

/**
 * The messages pinned in the room, under the header: one at a time with its place among them. A tap jumps to the one
 * shown and moves the bar on to the next, and the bar also moves on by itself every few seconds.
 */
@Composable
fun PinnedBar(pinned: List<Quote>, shown: Int, onShown: (Int) -> Unit, onJump: (Quote) -> Unit) {
    if (pinned.isEmpty()) return
    val index = shown.mod(pinned.size)
    val quote = pinned[index]
    LaunchedEffect(index, pinned.size) {
        if (pinned.size < 2) return@LaunchedEffect
        delay(PIN_CYCLE_MS)
        onShown(index + 1)
    }
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().background(colors.surfaceContainerLow)
            .clickable {
                onJump(quote)
                onShown(index + 1)
            }
            .padding(horizontal = Spacing.L, vertical = Spacing.S).testTag("pinned-bar"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.M),
    ) {
        Icon(painterResource(R.drawable.ic_pin), null, Modifier.size(20.dp), tint = colors.primary)
        AnimatedContent(
            index,
            transitionSpec = { fadeIn(tween(Motion.CONTEXT_MS)) togetherWith fadeOut(tween(Motion.CONTEXT_MS)) },
            label = "pinned message",
        ) { at ->
            val current = pinned.getOrNull(at) ?: quote
            Column {
                val title = if (pinned.size > 1) {
                    stringResource(R.string.pinned_of, at + 1, pinned.size)
                } else {
                    stringResource(R.string.pinned_one)
                }
                Text(title, style = MaterialTheme.typography.labelMedium, color = colors.primary)
                Text(
                    current.look().let { "${it.author}: ${it.excerpt}" },
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
