package chat.buccanet.android.ui.theme

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Optical corrections: shapes whose weight sits away from the centre of their box move so they look centred, and
 * overlaps account for what the eye sees rather than the boxes.
 */
object Optical {
    /**
     * The send arrow is a notched triangle whose weight sits about 2.5 units of 24 toward its back. It moves this far
     * toward the end, a little more than half the gap, which reads as centred in its round button.
     */
    val SendArrowNudge = 1.5.dp

    /**
     * How much the faces of a stack overlap. Each face wears a ring in the ground colour that the eye does not see, so
     * the boxes overlap by a quarter of a face plus one and a half rings, for the visible faces to overlap by a
     * quarter of what shows.
     */
    fun faceStackOverlap(size: Dp, ring: Dp): Dp = size / 4 + ring * 1.5f
}
