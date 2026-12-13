package chat.buccanet.android.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color

/**
 * How strongly a state covers its control. A control is normal, pressed, selected, busy, disabled, in error or done;
 * busy is the spinner of [ActionButton] and [SecondaryButton], the others take these layers and [StateColors].
 */
object StateLayer {
    /** The layer over a control under the finger, from the first contact: a held message, a pressed row. */
    const val PRESSED = 0.10f

    /** The layer over a selected message, and over a message a jump brought into view. */
    const val SELECTED = 0.12f

    /** The content of a control that takes no tap. */
    const val DISABLED_CONTENT = 0.38f

    /** Something that cannot be chosen for a reason the row says, as a contact the room cannot reach. */
    const val UNREACHABLE = 0.45f
}

/** The colours of the states of a control, from the preset's palette. */
@Immutable
class StateColors(
    val pressed: Color,
    val selected: Color,
    val error: Color,
    val errorContainer: Color,
    val success: Color,
)

/** The state colours of the preset being drawn. */
val Buccanet.states: StateColors
    @Composable @ReadOnlyComposable
    get() {
        val scheme = MaterialTheme.colorScheme
        return StateColors(
            pressed = scheme.onSurface.copy(alpha = StateLayer.PRESSED),
            selected = scheme.primary.copy(alpha = StateLayer.SELECTED),
            error = scheme.error,
            errorContainer = scheme.errorContainer,
            success = accents.success,
        )
    }
