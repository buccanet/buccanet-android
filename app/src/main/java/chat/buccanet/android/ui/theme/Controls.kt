package chat.buccanet.android.ui.theme

import chat.buccanet.android.R
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Icon
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * The screen's main action: green with dark ink in Everyday, a phosphor outline in Terminal. While
 * [busy] it shows a spinner and takes no tap.
 */
@Composable
fun ActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    busy: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val inner = busyContent(busy, content)
    if (Buccanet.terminal) {
        val colors = MaterialTheme.colorScheme
        OutlinedButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled && !busy,
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(1.dp, if (enabled) colors.primary else colors.outlineVariant),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.primary),
            content = inner,
        )
    } else {
        val accents = Buccanet.accents
        Button(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled && !busy,
            colors = ButtonDefaults.buttonColors(containerColor = accents.action, contentColor = accents.onAction),
            content = inner,
        )
    }
}

/**
 * A quieter companion to [ActionButton]: a grey tonal button in Everyday, a dim outline in
 * Terminal. While [busy] it shows a spinner and takes no tap.
 */
@Composable
fun SecondaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    busy: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val inner = busyContent(busy, content)
    if (Buccanet.terminal) {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier,
            enabled = !busy,
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(1.dp, colors.outline),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.onSurface),
            content = inner,
        )
    } else {
        FilledTonalButton(
            onClick = onClick,
            modifier = modifier,
            enabled = !busy,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = colors.surfaceContainerHighest,
                contentColor = colors.onSurface,
            ),
            content = inner,
        )
    }
}

/** A button's content, or an 18 dp spinner in its content colour while [busy]. */
private fun busyContent(busy: Boolean, content: @Composable RowScope.() -> Unit): @Composable RowScope.() -> Unit = {
    if (busy) {
        CircularProgressIndicator(Modifier.size(18.dp), color = LocalContentColor.current, strokeWidth = 2.dp)
    } else {
        content()
    }
}

/** The lowercase wordmark in the preset's green: the phone's sans in Everyday, monospace in Terminal. */
@Composable
fun Wordmark(modifier: Modifier = Modifier) {
    Text(
        "buccanet",
        modifier,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        maxLines = 1,
        autoSize = TextAutoSize.StepBased(
            minFontSize = MaterialTheme.typography.titleSmall.fontSize,
            maxFontSize = MaterialTheme.typography.titleLarge.fontSize,
        ),
    )
}

/** A short line as written in Everyday; Terminal writes every word of its interface in lowercase. */
@Composable
@ReadOnlyComposable
fun presetCase(text: String): String = if (Buccanet.terminal) text.lowercase() else text

/** A control's label as written in Everyday; Terminal writes it as a bracketed lowercase command: `[ let in ]`. */
@Composable
@ReadOnlyComposable
fun commandLabel(label: String): String = if (Buccanet.terminal) "[ ${label.lowercase()} ]" else label

/** A list section's title, read as a heading by TalkBack. */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        if (Buccanet.terminal) "# ${text.lowercase()}" else text,
        modifier.padding(start = 16.dp, top = 20.dp, end = 16.dp, bottom = 6.dp).semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** The send arrow, moved by [Optical.SendArrowNudge] so it looks centred in its button. */
@Composable
fun SendArrow(contentDescription: String?) {
    Icon(painterResource(R.drawable.ic_send), contentDescription, Modifier.offset(x = Optical.SendArrowNudge))
}
