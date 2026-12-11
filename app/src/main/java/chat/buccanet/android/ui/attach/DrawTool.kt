package chat.buccanet.android.ui.attach

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.ui.theme.Spacing

/** The pens of the drawing tool. */
private val Pens =
    listOf(Color.White, Color.Black, Color(0xFFE53935), Color(0xFFFFB300), Color(0xFF43A047), Color(0xFF1E88E5))

/** One stroke of the drawing: its points, its colour. */
private class PenStroke(val points: List<Offset>, val color: Color)

/**
 * Drawing over the photo: a pen colour, strokes that follow the finger smoothly, and Undo that takes back the last
 * stroke alone. Done keeps the drawing at the size of the photo as shown, which the sending stretches over the photo.
 */
@Composable
fun DrawTool(photo: Bitmap, item: Picked, onDone: () -> Unit) {
    val strokes = remember { mutableStateListOf<PenStroke>() }
    var current by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var pen by remember { mutableStateOf(Pens[2]) }
    var area by remember { mutableStateOf(IntSize.Zero) }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth().padding(Spacing.L), contentAlignment = Alignment.Center) {
            Box(Modifier.aspectRatio(photo.width / photo.height.toFloat()).onSizeChanged { area = it }) {
                Image(photo.asImageBitmap(), null, Modifier.fillMaxSize())
                Canvas(
                    Modifier.fillMaxSize().testTag("draw-canvas").pointerInput(pen) {
                        detectDragGestures(
                            onDragStart = { current = listOf(it) },
                            onDragEnd = {
                                strokes += PenStroke(current, pen)
                                current = emptyList()
                            },
                        ) { change, _ ->
                            change.consume()
                            current = current + change.position
                        }
                    },
                ) {
                    strokes.forEach { drawStroke(it.points, it.color) }
                    drawStroke(current, pen)
                }
            }
        }
        PenRow(
            pen,
            onPen = { pen = it },
            canUndo = strokes.isNotEmpty(),
            onUndo = { strokes.removeAt(strokes.lastIndex) },
        )
        ToolDone(Modifier.align(Alignment.CenterHorizontally), onCancel = onDone) {
            if (strokes.isNotEmpty() && area.width > 0) item.drawing = render(strokes, area)
            onDone()
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawStroke(points: List<Offset>, color: Color) {
    if (points.size < 2) return
    drawPath(smooth(points), color, style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** A path through the points, smoothed with quadratic curves between their midpoints. */
private fun smooth(points: List<Offset>): Path = Path().apply {
    moveTo(points.first().x, points.first().y)
    for (i in 1 until points.size) {
        val previous = points[i - 1]
        val middle = (previous + points[i]) / 2f
        quadraticTo(previous.x, previous.y, middle.x, middle.y)
    }
    lineTo(points.last().x, points.last().y)
}

/** The strokes on a transparent bitmap the size they were drawn on. */
private fun render(strokes: List<PenStroke>, area: IntSize): Bitmap {
    val bitmap = Bitmap.createBitmap(area.width, area.height, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        style = android.graphics.Paint.Style.STROKE
        strokeCap = android.graphics.Paint.Cap.ROUND
        strokeJoin = android.graphics.Paint.Join.ROUND
        strokeWidth = area.width / 120f + 4f
    }
    strokes.forEach { stroke ->
        paint.color = stroke.color.toArgb()
        canvas.drawPath(smooth(stroke.points).asAndroidPath(), paint)
    }
    return bitmap
}

@Composable
private fun PenRow(pen: Color, onPen: (Color) -> Unit, canUndo: Boolean, onUndo: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(Spacing.S),
        horizontalArrangement = Arrangement.spacedBy(Spacing.M, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Pens.forEach { color ->
            // Every pen has an outline, so the black one shows on the black screen; the chosen one a thicker white ring.
            val ring = if (color == pen) {
                Modifier.border(3.dp, Color.White, CircleShape)
            } else {
                Modifier.border(1.dp, Color.Gray, CircleShape)
            }
            Box(
                Modifier.size(32.dp).then(ring).padding(4.dp).background(color, CircleShape)
                    .clickable { onPen(color) }.testTag("pen"),
            )
        }
        IconButton(onClick = onUndo, enabled = canUndo, modifier = Modifier.testTag("draw-undo")) {
            Icon(painterResource(R.drawable.ic_undo), stringResource(R.string.attach_undo), tint = Color.White)
        }
    }
}

/** Cancel and Done under a tool. */
@Composable
fun ToolDone(modifier: Modifier, onCancel: () -> Unit, onDone: () -> Unit) {
    Row(modifier.padding(Spacing.S), horizontalArrangement = Arrangement.spacedBy(Spacing.L)) {
        TextButton(onClick = onCancel, modifier = Modifier.testTag("tool-cancel")) {
            Text(stringResource(R.string.common_cancel), color = Color.White)
        }
        TextButton(onClick = onDone, modifier = Modifier.testTag("tool-done")) {
            Text(stringResource(R.string.common_done), color = Color.White)
        }
    }
}
