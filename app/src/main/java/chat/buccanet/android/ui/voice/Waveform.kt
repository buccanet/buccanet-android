package chat.buccanet.android.ui.voice

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp

/** The width of one bar and the gap after it. */
private val BarWidth = 3.dp
private val BarGap = 2.dp

/** The shortest bar, so silence still draws a line. */
private val BarFloor = 2.dp

/** Digits of one width, so a running timer never moves what follows it. */
val TabularDigits = TextStyle(fontFeatureSettings = "tnum")

/** A waveform of the core as levels between 0 and 1: each of its bytes from 0 to 255. */
fun levelsOf(waveform: ByteArray): List<Float> = waveform.map { (it.toInt() and 0xFF) / 255f }

/** A length of time as m:ss, or h:mm:ss past an hour. */
fun clock(ms: Long): String {
    val total = (ms.coerceAtLeast(0L) / 1000).toInt()
    val hours = total / 3600
    val minutes = total % 3600 / 60
    val seconds = total % 60
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds) else "%d:%02d".format(minutes, seconds)
}

/**
 * Small rounded bars, one per level, spread over the width. The bars up to [progress], a share between 0 and 1, take
 * [played]; the rest take [rest].
 */
@Composable
fun WaveformBars(levels: List<Float>, progress: Float, played: Color, rest: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        if (levels.isEmpty()) return@Canvas
        val step = (BarWidth + BarGap).toPx()
        val count = (size.width / step).toInt().coerceAtLeast(1)
        val bar = BarWidth.toPx()
        val floor = BarFloor.toPx()
        val radius = CornerRadius(bar / 2, bar / 2)
        repeat(count) { index ->
            val level = levels[index * levels.size / count]
            val height = (level * size.height).coerceIn(floor, size.height)
            val color = if ((index + 0.5f) / count <= progress) played else rest
            val top = (size.height - height) / 2
            drawRoundRect(color, Offset(index * step, top), Size(bar, height), radius)
        }
    }
}

/** A time in tabular digits. */
@Composable
fun TimeText(ms: Long, color: Color, modifier: Modifier = Modifier) {
    Text(clock(ms), modifier, style = MaterialTheme.typography.labelMedium.merge(TabularDigits), color = color)
}
