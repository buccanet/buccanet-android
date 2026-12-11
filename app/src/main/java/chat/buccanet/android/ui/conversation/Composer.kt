package chat.buccanet.android.ui.conversation

import android.view.KeyCharacterMap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.ui.theme.Buccanet
import chat.buccanet.android.ui.theme.Spacing
import uniffi.buccanet_ffi.RoomInfo

internal val Keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)

/** A draft grows to five lines, then scrolls. */
internal val ComposerLines = TextFieldLineLimits.MultiLine(maxHeightInLines = 5)

/** The side buttons' size, the 48 dp touch target, and the lift that centres them on a one line field. */
private val ButtonSize = 48.dp
private val ButtonLift = Spacing.XS

/**
 * Enter on a hardware keyboard sends and Shift+Enter starts a new line, as on a computer. The on screen keyboard's
 * Enter keeps writing a new line, and a word still being composed by the keyboard is never sent.
 */
internal fun Modifier.sendsOnEnter(composition: Composition): Modifier = onPreviewKeyEvent { event ->
    val native = event.nativeKeyEvent
    val hardware = native.deviceId != KeyCharacterMap.VIRTUAL_KEYBOARD
    val enter = event.key == Key.Enter || event.key == Key.NumPadEnter
    if (!enter || !hardware || event.isShiftPressed || composition.input.composition != null) {
        return@onPreviewKeyEvent false
    }
    if (event.type == KeyEventType.KeyDown) composition.send()
    true
}

/**
 * Where the person writes. Everyday: a pill between the invite button and a green send button.
 * Terminal: a prompt that names the person and the room. [prompt] is the room's name in Everyday
 * and the `me@room` prompt in Terminal.
 */
@Composable
fun Composer(composition: Composition, room: RoomInfo, invites: Invites, prompt: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Mentions(composition, room)
        ComposerContext(composition)
        if (Buccanet.terminal) {
            TerminalComposer(composition, invites, prompt, Modifier)
        } else {
            EverydayComposer(composition, invites, prompt, Modifier)
        }
    }
}

/** The members the `@` word before the cursor may name, in a group. */
@Composable
private fun Mentions(composition: Composition, room: RoomInfo) {
    val input = composition.input
    val query = mentionQuery(input.text, input.selection.end).takeIf { input.selection.collapsed } ?: return
    val choices = mentionChoices(room, query.word)
    MentionPicker(choices, onPick = { composition.insertMention(query, it.insert) })
}

@Composable
private fun EverydayComposer(composition: Composition, invites: Invites, roomName: String, modifier: Modifier) {
    val accents = Buccanet.accents
    val colors = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().padding(Spacing.S),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(Spacing.S),
    ) {
        FilledTonalIconButton(
            onClick = invites::start,
            modifier = Modifier.padding(bottom = ButtonLift).size(ButtonSize),
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = colors.surfaceContainerHigh,
                contentColor = colors.onSurface,
            ),
        ) { InviteIcon(invites.busy) }
        EverydayField(composition, roomName, Modifier.weight(1f))
        FilledIconButton(
            onClick = composition::send,
            enabled = composition.ready,
            modifier = Modifier.padding(bottom = ButtonLift).size(ButtonSize).testTag("send"),
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = accents.action,
                contentColor = accents.onAction,
            ),
        ) { Icon(painterResource(R.drawable.ic_send), stringResource(R.string.conversation_send)) }
    }
}

@Composable
private fun EverydayField(composition: Composition, roomName: String, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    TextField(
        state = composition.input,
        modifier = modifier.sendsOnEnter(composition).testTag("composer"),
        placeholder = {
            Text(
                stringResource(R.string.conversation_placeholder, roomName),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        shape = MaterialTheme.shapes.extraLarge,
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
}

@Composable
private fun TerminalComposer(composition: Composition, invites: Invites, prompt: String, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val square = MaterialTheme.shapes.small
    val border = BorderStroke(1.dp, colors.primary)
    Column(modifier) {
        HorizontalDivider(color = colors.outlineVariant)
        Row(
            Modifier.fillMaxWidth().padding(Spacing.S),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(Spacing.S),
        ) {
            OutlinedIconButton(
                onClick = invites::start,
                modifier = Modifier.padding(bottom = ButtonLift).size(ButtonSize),
                shape = square,
                border = border,
            ) { InviteIcon(invites.busy) }
            PromptField(composition, prompt, Modifier.weight(1f))
            OutlinedIconButton(
                onClick = composition::send,
                enabled = composition.ready,
                modifier = Modifier.padding(bottom = ButtonLift).size(ButtonSize).testTag("send"),
                shape = square,
                border = if (composition.ready) border else BorderStroke(1.dp, colors.outlineVariant),
                colors = IconButtonDefaults.outlinedIconButtonColors(contentColor = colors.primary),
            ) { Icon(painterResource(R.drawable.ic_send), stringResource(R.string.conversation_send)) }
        }
    }
}

@Composable
private fun InviteIcon(busy: Boolean) {
    if (busy) {
        CircularProgressIndicator(Modifier.size(20.dp), color = LocalContentColor.current, strokeWidth = 2.dp)
    } else {
        Icon(painterResource(R.drawable.ic_add), stringResource(R.string.conversation_invite))
    }
}
