package chat.buccanet.android.ui.theme

import androidx.compose.ui.unit.dp

/**
 * The spacing scale, on a 4 dp grid. Related things sit closer than independent groups: [XXS] holds the bubbles of
 * one run together, [S] separates the lines of one item, [L] the edges of a screen and [XL] the sections of a sheet.
 * Every padding and gap of the app comes from this scale.
 */
object Spacing {
    /** Half a step, between the bubbles of one run. */
    val XXS = 2.dp
    val XS = 4.dp
    val S = 8.dp
    val M = 12.dp
    val L = 16.dp
    val XL = 24.dp
    val XXL = 32.dp
    val XXXL = 48.dp

    /** The least height of anything a finger taps or picks, a row of choices included. */
    val TouchTarget = 48.dp
}
