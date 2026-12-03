package chat.buccanet.android.ui.conversation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.ui.theme.Buccanet

internal val Keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)

/** A draft grows to five lines, then scrolls. */
internal val ComposerLines = TextFieldLineLimits.MultiLine(maxHeightInLines = 5)

/**
 * Where the person writes. Everyday: a pill between the invite button and a green send button.
 * Terminal: a prompt that names the person and the room. [prompt] is the room's name in Everyday
 * and the `me@room` prompt in Terminal.
 */
@Composable
fun Composer(outbox: Outbox, invites: Invites, prompt: String, modifier: Modifier = Modifier) {
    if (Buccanet.terminal) TerminalComposer(outbox, invites, prompt, modifier) else EverydayComposer(outbox, invites, prompt, modifier)
}

@Composable
private fun EverydayComposer(outbox: Outbox, invites: Invites, roomName: String, modifier: Modifier) {
    val accents = Buccanet.accents
    val colors = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        FilledTonalIconButton(
            onClick = invites::start,
            modifier = Modifier.padding(bottom = 4.dp).size(48.dp),
            colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = colors.surfaceContainerHigh, contentColor = colors.onSurface),
        ) { InviteIcon(invites.busy) }
        TextField(
            state = outbox.draft,
            modifier = Modifier.weight(1f).testTag("composer"),
            placeholder = { Text("Message $roomName", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            shape = RoundedCornerShape(26.dp),
            lineLimits = ComposerLines,
            keyboardOptions = Keyboard,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = colors.surfaceContainerHigh,
                unfocusedContainerColor = colors.surfaceContainerHigh,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                cursorColor = colors.primary,
            ),
        )
        FilledIconButton(
            onClick = outbox::send,
            enabled = outbox.ready,
            modifier = Modifier.padding(bottom = 4.dp).size(48.dp).testTag("send"),
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = accents.action, contentColor = accents.onAction),
        ) { Icon(painterResource(R.drawable.ic_send), "Send") }
    }
}

@Composable
private fun TerminalComposer(outbox: Outbox, invites: Invites, prompt: String, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val square = MaterialTheme.shapes.small
    val border = BorderStroke(1.dp, colors.primary)
    Column(modifier) {
        HorizontalDivider(color = colors.outlineVariant)
        Row(
            Modifier.fillMaxWidth().padding(8.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedIconButton(onClick = invites::start, modifier = Modifier.padding(bottom = 4.dp).size(48.dp), shape = square, border = border) {
                InviteIcon(invites.busy)
            }
            PromptField(outbox, prompt, Modifier.weight(1f))
            OutlinedIconButton(
                onClick = outbox::send,
                enabled = outbox.ready,
                modifier = Modifier.padding(bottom = 4.dp).size(48.dp).testTag("send"),
                shape = square,
                border = if (outbox.ready) border else BorderStroke(1.dp, colors.outlineVariant),
                colors = IconButtonDefaults.outlinedIconButtonColors(contentColor = colors.primary),
            ) { Icon(painterResource(R.drawable.ic_send), "Send") }
        }
    }
}

@Composable
private fun InviteIcon(busy: Boolean) {
    if (busy) {
        CircularProgressIndicator(Modifier.size(20.dp), color = LocalContentColor.current, strokeWidth = 2.dp)
    } else {
        Icon(painterResource(R.drawable.ic_add), "Invite to this room")
    }
}
