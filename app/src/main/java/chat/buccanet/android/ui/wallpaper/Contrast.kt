package chat.buccanet.android.ui.wallpaper

import androidx.compose.ui.graphics.Color
import kotlin.math.pow

/** The contrast WCAG asks of body text on its ground. */
const val TEXT_CONTRAST = 4.5

/** The light a colour gives as WCAG measures it, from 0 for black to 1 for white. */
fun relativeLuminance(color: Color): Double {
    fun channel(value: Float): Double {
        val c = value.toDouble()
        return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }
    return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
}

/** The WCAG contrast ratio of two opaque colours, from 1 for the same colour to 21 for black on white. */
fun contrastRatio(a: Color, b: Color): Double {
    val lighter = maxOf(relativeLuminance(a), relativeLuminance(b))
    val darker = minOf(relativeLuminance(a), relativeLuminance(b))
    return (lighter + 0.05) / (darker + 0.05)
}

/** Black or white, whichever reads better on [fill]. */
fun inkFor(fill: Color): Color =
    if (contrastRatio(Color.Black, fill) >= contrastRatio(Color.White, fill)) Color.Black else Color.White
