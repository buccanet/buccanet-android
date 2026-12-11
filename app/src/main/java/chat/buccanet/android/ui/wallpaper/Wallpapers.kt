package chat.buccanet.android.ui.wallpaper

import androidx.annotation.StringRes
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import chat.buccanet.android.R

/** How a wallpaper is drawn: one tone, a soft gradient, or a tone with a light pattern over it. */
enum class Pattern { SOLID, GRADIENT, DOTS, WAVES }

/** Two tones of a wallpaper in one theme; a solid wallpaper uses the first. */
class Tones(val from: Color, val to: Color)

/**
 * The wallpapers a room may take, each with a light and a dark variant that follows the theme. None leaves the
 * conversation on the theme's ground. Ids are stored, so they never change.
 */
enum class Wallpaper(
    val id: String,
    @param:StringRes val label: Int,
    val pattern: Pattern,
    val light: Tones,
    val dark: Tones,
) {
    NONE(
        "none",
        R.string.wallpaper_none,
        Pattern.SOLID,
        Tones(Color.Unspecified, Color.Unspecified),
        Tones(Color.Unspecified, Color.Unspecified),
    ),
    MIST(
        "mist",
        R.string.wallpaper_mist,
        Pattern.SOLID,
        Tones(Color(0xFFE6ECEF), Color(0xFFE6ECEF)),
        Tones(Color(0xFF1B2328), Color(0xFF1B2328)),
    ),
    SAND(
        "sand",
        R.string.wallpaper_sand,
        Pattern.SOLID,
        Tones(Color(0xFFF1E8D8), Color(0xFFF1E8D8)),
        Tones(Color(0xFF2A241B), Color(0xFF2A241B)),
    ),
    SAGE(
        "sage",
        R.string.wallpaper_sage,
        Pattern.SOLID,
        Tones(Color(0xFFDDE8D6), Color(0xFFDDE8D6)),
        Tones(Color(0xFF1C261A), Color(0xFF1C261A)),
    ),
    DAWN(
        "dawn",
        R.string.wallpaper_dawn,
        Pattern.GRADIENT,
        Tones(Color(0xFFFFE3D3), Color(0xFFE2E5FF)),
        Tones(Color(0xFF3A2620), Color(0xFF1F2340)),
    ),
    LAGOON(
        "lagoon",
        R.string.wallpaper_lagoon,
        Pattern.GRADIENT,
        Tones(Color(0xFFD5F3EC), Color(0xFFD6E6FB)),
        Tones(Color(0xFF12302B), Color(0xFF15263B)),
    ),
    DUSK(
        "dusk",
        R.string.wallpaper_dusk,
        Pattern.GRADIENT,
        Tones(Color(0xFFEDE4FF), Color(0xFFFDE0EF)),
        Tones(Color(0xFF2A2140), Color(0xFF3A1F33)),
    ),
    DOTS(
        "dots",
        R.string.wallpaper_dots,
        Pattern.DOTS,
        Tones(Color(0xFFF2F0EA), Color(0xFF8A8577)),
        Tones(Color(0xFF1E1E1C), Color(0xFF6E6A60)),
    ),
    WAVES(
        "waves",
        R.string.wallpaper_waves,
        Pattern.WAVES,
        Tones(Color(0xFFE3EEF5), Color(0xFF6C8FA6)),
        Tones(Color(0xFF16222B), Color(0xFF4D6B80)),
    ),
    ;

    fun tones(dark: Boolean): Tones = if (dark) this.dark else light

    companion object {
        fun of(id: String?): Wallpaper = entries.firstOrNull { it.id == id } ?: NONE
    }
}

/**
 * The colours the person's own bubbles may take in a room. Default keeps the theme's green. Each fill has a light and
 * a dark variant, and its ink is black or white by WCAG contrast.
 */
enum class BubbleColour(val id: String, @param:StringRes val label: Int, val light: Color, val dark: Color) {
    DEFAULT("default", R.string.bubble_default, Color.Unspecified, Color.Unspecified),
    OCEAN("ocean", R.string.bubble_ocean, Color(0xFF2F7CF6), Color(0xFF8DB8FF)),
    VIOLET("violet", R.string.bubble_violet, Color(0xFF7246E8), Color(0xFFC4AEFF)),
    CORAL("coral", R.string.bubble_coral, Color(0xFFD24E14), Color(0xFFFF9E6E)),
    AMBER("amber", R.string.bubble_amber, Color(0xFFF2C14E), Color(0xFFF2C14E)),
    TEAL("teal", R.string.bubble_teal, Color(0xFF0B7F69), Color(0xFF6FD8BF)),
    ROSE("rose", R.string.bubble_rose, Color(0xFFC02A72), Color(0xFFF59CC8)),
    ;

    fun fill(dark: Boolean): Color = if (dark) this.dark else light

    companion object {
        fun of(id: String?): BubbleColour = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

/** The spacing of the dots and the waves as a share of the shorter side, and how strongly they show. */
private const val PATTERN_STEP = 0.06f
private const val PATTERN_ALPHA = 0.14f

/** Paints a wallpaper over the whole of this draw scope. */
fun DrawScope.paintWallpaper(wallpaper: Wallpaper, dark: Boolean) {
    if (wallpaper == Wallpaper.NONE) return
    val tones = wallpaper.tones(dark)
    when (wallpaper.pattern) {
        Pattern.SOLID -> drawRect(tones.from)

        Pattern.GRADIENT -> drawRect(
            Brush.linearGradient(listOf(tones.from, tones.to), Offset.Zero, Offset(size.width, size.height)),
        )

        Pattern.DOTS -> {
            drawRect(tones.from)
            dots(tones.to)
        }

        Pattern.WAVES -> {
            drawRect(tones.from)
            waves(tones.to)
        }
    }
}

private fun DrawScope.dots(ink: Color) {
    val step = size.minDimension * PATTERN_STEP
    val radius = step / 10f
    var y = step / 2f
    var row = 0
    while (y < size.height) {
        var x = if (row % 2 == 0) step / 2f else step
        while (x < size.width) {
            drawCircle(ink.copy(alpha = PATTERN_ALPHA), radius, Offset(x, y))
            x += step
        }
        y += step
        row++
    }
}

private fun DrawScope.waves(ink: Color) {
    val step = size.minDimension * PATTERN_STEP * 1.6f
    val stroke = Stroke(width = step / 12f)
    var y = step
    while (y < size.height + step) {
        val path = Path().apply {
            moveTo(0f, y)
            var x = 0f
            while (x < size.width) {
                quadraticTo(x + step / 2f, y - step / 3f, x + step, y)
                x += step
            }
        }
        drawPath(path, ink.copy(alpha = PATTERN_ALPHA), style = stroke)
        y += step
    }
}
