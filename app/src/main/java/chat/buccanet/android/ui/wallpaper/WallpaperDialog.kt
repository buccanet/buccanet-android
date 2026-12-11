package chat.buccanet.android.ui.wallpaper

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.ui.theme.Buccanet
import chat.buccanet.android.ui.theme.SectionTitle
import chat.buccanet.android.ui.theme.Spacing

private val Swatch = 56.dp
private val PreviewHeight = 220.dp
private val PreviewBubble = RoundedCornerShape(18.dp)

/**
 * Chooses a room's wallpaper and the colour of the person's own bubbles, with a live preview of a date chip and two
 * bubbles over the wallpaper. Nothing changes until Apply, and the choice is this room's alone.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WallpaperDialog(store: WallpaperStore, roomId: String, onDismiss: () -> Unit) {
    var choice by remember { mutableStateOf(store.choice(roomId)) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(Modifier.fillMaxWidth().padding(bottom = Spacing.XL).testTag("wallpaper-sheet")) {
            Text(
                stringResource(R.string.wallpaper_title),
                Modifier.padding(horizontal = Spacing.L),
                style = MaterialTheme.typography.titleLarge,
            )
            Preview(choice)
            SectionTitle(stringResource(R.string.wallpaper_section))
            WallpaperRow(choice.wallpaper) { choice = choice.copy(wallpaper = it) }
            SectionTitle(stringResource(R.string.bubble_section))
            BubbleRow(choice.bubble) { choice = choice.copy(bubble = it) }
            Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.L), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss, modifier = Modifier.testTag("wallpaper-cancel")) {
                    Text(stringResource(R.string.wallpaper_cancel))
                }
                TextButton(
                    onClick = {
                        store.set(roomId, choice)
                        onDismiss()
                    },
                    modifier = Modifier.testTag("wallpaper-apply"),
                ) { Text(stringResource(R.string.wallpaper_apply)) }
            }
        }
    }
}

/** A date chip, a bubble of another member and one of the person, over the chosen wallpaper. */
@Composable
private fun Preview(choice: RoomChoice) {
    val look = roomLook(choice)
    val colors = MaterialTheme.colorScheme
    val accents = Buccanet.accents
    val shape = MaterialTheme.shapes.large
    RoomBackground(
        look,
        Modifier.padding(Spacing.L).fillMaxWidth().height(PreviewHeight).clip(shape)
            .background(colors.background).border(1.dp, colors.outlineVariant, shape).testTag("wallpaper-preview"),
    ) {
        Column(Modifier.fillMaxWidth().padding(Spacing.M), verticalArrangement = Arrangement.spacedBy(Spacing.S)) {
            val chip = look?.takeIf { it.onWallpaper }?.chip ?: Color.Transparent
            Text(
                stringResource(R.string.wallpaper_preview_day),
                Modifier.align(Alignment.CenterHorizontally).background(chip, MaterialTheme.shapes.small)
                    .padding(horizontal = Spacing.M, vertical = Spacing.XS),
                style = MaterialTheme.typography.labelLarge,
                color = look?.onChip ?: colors.onSurfaceVariant,
            )
            SampleBubble(
                stringResource(R.string.wallpaper_preview_theirs),
                accents.theirBubble,
                colors.onSurface,
                Alignment.Start,
            )
            val fill = look?.ownBubble ?: accents.ownBubble
            val ink = look?.onOwnBubble ?: accents.onOwnBubble
            SampleBubble(stringResource(R.string.wallpaper_preview_mine), fill, ink, Alignment.End)
        }
    }
}

@Composable
private fun SampleBubble(text: String, fill: Color, ink: Color, side: Alignment.Horizontal) {
    Box(
        Modifier.fillMaxWidth(),
        contentAlignment = if (side == Alignment.End) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Text(
            text,
            Modifier.background(fill, PreviewBubble).padding(horizontal = Spacing.M, vertical = Spacing.S),
            style = MaterialTheme.typography.bodyLarge,
            color = ink,
        )
    }
}

@Composable
private fun WallpaperRow(chosen: Wallpaper, onChoose: (Wallpaper) -> Unit) {
    val dark = themeIsDark()
    LazyRow(
        contentPadding = PaddingValues(horizontal = Spacing.L),
        horizontalArrangement = Arrangement.spacedBy(Spacing.M),
    ) {
        items(Wallpaper.entries, key = { it.id }) { wallpaper ->
            val label = stringResource(wallpaper.label)
            SwatchCell(
                label,
                wallpaper == chosen,
                MaterialTheme.shapes.medium,
                "wallpaper-${wallpaper.id}",
                { onChoose(wallpaper) },
            ) {
                if (wallpaper == Wallpaper.NONE) {
                    Box(Modifier.size(Swatch).background(MaterialTheme.colorScheme.background))
                } else {
                    Canvas(Modifier.size(Swatch)) { paintWallpaper(wallpaper, dark) }
                }
            }
        }
    }
}

@Composable
private fun BubbleRow(chosen: BubbleColour, onChoose: (BubbleColour) -> Unit) {
    val dark = themeIsDark()
    val theme = Buccanet.accents.ownBubble
    LazyRow(
        contentPadding = PaddingValues(horizontal = Spacing.L),
        horizontalArrangement = Arrangement.spacedBy(Spacing.M),
    ) {
        items(BubbleColour.entries, key = { it.id }) { colour ->
            val fill = if (colour == BubbleColour.DEFAULT) theme else colour.fill(dark)
            SwatchCell(
                stringResource(colour.label),
                colour == chosen,
                CircleShape,
                "bubble-${colour.id}",
                { onChoose(colour) },
            ) {
                Box(Modifier.size(Swatch).background(fill))
            }
        }
    }
}

/** A swatch with its name under it; the chosen one has a ring in the primary colour. */
@Composable
private fun SwatchCell(
    label: String,
    chosen: Boolean,
    shape: Shape,
    tag: String,
    onClick: () -> Unit,
    swatch: @Composable () -> Unit,
) {
    val ring = if (chosen) {
        BorderStroke(3.dp, MaterialTheme.colorScheme.primary)
    } else {
        BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant,
        )
    }
    Column(
        Modifier.width(Swatch + Spacing.S).clickable(role = Role.RadioButton, onClick = onClick)
            .semantics {
                contentDescription = label
                selected = chosen
            }.testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.XS),
    ) {
        Box(Modifier.clip(shape).border(ring, shape)) { swatch() }
        Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}
