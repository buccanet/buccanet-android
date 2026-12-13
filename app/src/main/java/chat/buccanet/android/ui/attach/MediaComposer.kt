package chat.buccanet.android.ui.attach

import chat.buccanet.android.ui.theme.SendArrow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import chat.buccanet.android.R
import chat.buccanet.android.ui.theme.Spacing

/** The tool open on the photo shown. */
enum class Tool { NONE, CROP, DRAW }

/** What the preparation screen asks of the conversation: more items, and the sending. */
class ComposerRoutes(val onAdd: () -> Unit, val onSend: () -> Unit, val onClose: () -> Unit)

/**
 * The items picked, before anything is sent: the one shown large with its tools, a caption kept with each item, the
 * numbered strip to move between them, add or take one out, the HD choice and Send. Nothing leaves the phone before
 * Send; [sending] shows while the items are prepared.
 */
@Composable
fun MediaComposer(picking: Picking, sending: Boolean, routes: ComposerRoutes) {
    var tool by remember { mutableStateOf(Tool.NONE) }
    Dialog(
        onDismissRequest = routes.onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val insets = WindowInsets.safeDrawing.union(WindowInsets.ime)
        Column(Modifier.fillMaxSize().background(Color.Black).windowInsetsPadding(insets).testTag("media-composer")) {
            TopBar(picking, tool, onTool = { tool = it }, onClose = routes.onClose)
            val item = picking.items.getOrNull(picking.shown)
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (item != null) ItemView(item, tool, onToolDone = { tool = Tool.NONE })
            }
            if (tool == Tool.NONE && item != null) {
                Strip(picking, routes.onAdd)
                CaptionRow(item, sending, routes.onSend)
            }
        }
    }
}

@Composable
private fun TopBar(picking: Picking, tool: Tool, onTool: (Tool) -> Unit, onClose: () -> Unit) {
    val item = picking.items.getOrNull(picking.shown)
    Row(Modifier.fillMaxWidth().padding(Spacing.XS), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onClose, modifier = Modifier.testTag("composer-close")) {
            Icon(painterResource(R.drawable.ic_close), stringResource(R.string.attach_close), tint = Color.White)
        }
        Box(Modifier.weight(1f))
        if (item?.kind == PickedKind.IMAGE && tool == Tool.NONE) {
            ToolButton(R.drawable.ic_rotate, R.string.attach_rotate, "tool-rotate") { item.turn() }
            ToolButton(R.drawable.ic_crop, R.string.attach_crop, "tool-crop") { onTool(Tool.CROP) }
            ToolButton(R.drawable.ic_draw, R.string.attach_draw, "tool-draw") { onTool(Tool.DRAW) }
        }
        if (item?.kind != PickedKind.FILE && tool == Tool.NONE) {
            FilterChip(
                picking.hd,
                onClick = { picking.hd = !picking.hd },
                label = { Text(stringResource(R.string.attach_hd)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_hd), null) },
                modifier = Modifier.padding(horizontal = Spacing.S).testTag("tool-hd"),
            )
        }
    }
}

@Composable
private fun ToolButton(icon: Int, label: Int, tag: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.testTag(tag)) {
        Icon(painterResource(icon), stringResource(label), tint = Color.White)
    }
}

/** The item shown: a photo with its edits and tools, a video with its trim, or a document's card. */
@Composable
private fun ItemView(item: Picked, tool: Tool, onToolDone: () -> Unit) {
    when (item.kind) {
        PickedKind.IMAGE -> PhotoEditor(item, tool, onToolDone)
        PickedKind.VIDEO -> VideoTrimmer(item)
        PickedKind.FILE -> DocumentCard(item)
    }
}

/** The numbered strip of the items; a tap shows one, its cross takes it out, and + picks more. */
@Composable
private fun Strip(picking: Picking, onAdd: () -> Unit) {
    LazyRow(
        Modifier.fillMaxWidth().padding(vertical = Spacing.S).testTag("composer-strip"),
        horizontalArrangement = Arrangement.spacedBy(Spacing.S),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = Spacing.L),
    ) {
        itemsIndexed(picking.items, key = { _, item -> item.id }) { index, item ->
            StripCell(
                item,
                index,
                chosen = index == picking.shown,
                onShow = { picking.shown = index },
                onRemove = { picking.remove(item) },
            )
        }
        item(key = "add") {
            Box(
                Modifier.size(56.dp).clip(MaterialTheme.shapes.small).background(Color.DarkGray).clickable(
                    onClick = onAdd,
                )
                    .testTag("composer-add"),
                contentAlignment = Alignment.Center,
            ) { Icon(painterResource(R.drawable.ic_add), stringResource(R.string.attach_more), tint = Color.White) }
        }
    }
}

@Composable
private fun StripCell(item: Picked, index: Int, chosen: Boolean, onShow: () -> Unit, onRemove: () -> Unit) {
    val shape = MaterialTheme.shapes.small
    val ring = if (chosen) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape) else Modifier
    Box(
        Modifier.size(56.dp).then(ring).clip(MaterialTheme.shapes.small).clickable(onClick = onShow).testTag(
            "composer-item",
        ),
    ) {
        ItemThumb(item, Modifier.fillMaxSize())
        Text(
            "${index + 1}",
            Modifier.align(Alignment.TopStart).padding(2.dp).background(MaterialTheme.colorScheme.primary, CircleShape)
                .padding(horizontal = 6.dp),
            color = MaterialTheme.colorScheme.onPrimary,
            style = MaterialTheme.typography.labelSmall,
        )
        Icon(
            painterResource(R.drawable.ic_close),
            stringResource(R.string.attach_remove),
            Modifier.align(Alignment.TopEnd).size(20.dp).background(Color.Black.copy(alpha = 0.6f), CircleShape)
                .clickable(onClick = onRemove).testTag("composer-remove"),
            tint = Color.White,
        )
    }
}

/** The caption of the item shown, kept with it, and Send for every item. */
@Composable
private fun CaptionRow(item: Picked, sending: Boolean, onSend: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(Spacing.S),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(Spacing.S),
    ) {
        TextField(
            value = item.caption,
            onValueChange = { item.caption = it },
            modifier = Modifier.weight(1f).testTag("composer-caption"),
            placeholder = { Text(stringResource(R.string.attach_caption)) },
            shape = MaterialTheme.shapes.extraLarge,
            maxLines = 4,
        )
        FilledIconButton(
            onClick = onSend,
            enabled = !sending,
            modifier = Modifier.size(48.dp).testTag("composer-send"),
        ) {
            if (sending) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
                SendArrow(stringResource(R.string.conversation_send))
            }
        }
    }
}
