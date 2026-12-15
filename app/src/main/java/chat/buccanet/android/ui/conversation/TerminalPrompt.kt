package chat.buccanet.android.ui.conversation

import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import chat.buccanet.android.ui.theme.Spacing

/** The share of the line the prompt may take: most of it while the draft is empty, 40 % once the person types. */
private const val PROMPT_SHARE_EMPTY = 0.85f
private const val PROMPT_SHARE_TYPING = 0.4f

/** The prompt's outline fades while the field is not focused. */
private const val UNFOCUSED_ALPHA = 0.6f

/**
 * The Terminal composer's field: `me@room ›` then the draft. The draft gets the rest of the line
 * and the prompt ellipsizes first, so a short message reads on one line. The whole box is the text
 * field, so a tap on the prompt starts typing.
 */
@Composable
fun PromptField(composition: Composition, prompt: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val style = MaterialTheme.typography.bodyLarge
    val share = if (composition.input.text.isEmpty()) PROMPT_SHARE_EMPTY else PROMPT_SHARE_TYPING
    BasicTextField(
        state = composition.input,
        modifier = modifier.sendsOnEnter(composition).testTag("composer"),
        inputTransformation = composition.limit,
        textStyle = style.copy(color = colors.onSurface),
        keyboardOptions = Keyboard,
        lineLimits = ComposerLines,
        interactionSource = interaction,
        cursorBrush = SolidColor(colors.primary),
        decorator = { field ->
            val outline = colors.primary.copy(alpha = if (focused) 1f else UNFOCUSED_ALPHA)
            Box(
                Modifier.border(1.dp, outline, MaterialTheme.shapes.small)
                    .heightIn(min = 56.dp).padding(horizontal = Spacing.M, vertical = Spacing.L),
                contentAlignment = Alignment.CenterStart,
            ) {
                PromptLine(share, prompt = { Prompt(prompt) }, field = field)
            }
        },
    )
}

/** `me@room ›`: the name ellipsizes and the arrow stays. */
@Composable
private fun Prompt(prompt: String) {
    val colors = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.bodyLarge
    Row {
        Text(
            prompt,
            Modifier.weight(1f, fill = false),
            color = colors.primary,
            style = style,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(" › ", color = colors.primary, style = style, maxLines = 1)
    }
}

/** Lays the prompt out at most [share] of the width, then gives the field everything left. */
@Composable
private fun PromptLine(share: Float, prompt: @Composable () -> Unit, field: @Composable () -> Unit) {
    Layout(contents = listOf(prompt, field)) { (promptPart, fieldPart), constraints ->
        val width = constraints.maxWidth
        val shown = promptPart.first().measure(Constraints(maxWidth = (width * share).toInt()))
        val rest = width - shown.width
        val typed = fieldPart.first().measure(Constraints(minWidth = rest, maxWidth = rest))
        layout(width, maxOf(shown.height, typed.height)) {
            shown.place(0, 0)
            typed.place(shown.width, 0)
        }
    }
}
