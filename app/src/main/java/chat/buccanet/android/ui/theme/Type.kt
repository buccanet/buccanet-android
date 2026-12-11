package chat.buccanet.android.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import chat.buccanet.android.R

/** JetBrains Mono, bundled under the SIL Open Font License (assets/licenses). One variable file serves every weight. */
val JetBrainsMono = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map { weight ->
        val variation = FontVariation.Settings(FontVariation.weight(weight.weight))
        Font(R.font.jetbrains_mono, weight, variationSettings = variation)
    },
)

/** The corner radius of a bubble, and of the corner on the sender's side under the last bubble of a run. */
val BubbleRadius = 18.dp
val BubbleTailRadius = 6.dp

private val Base = Typography()

/** Everyday keeps Roboto, the phone's own face, on the Material scale. */
val EverydayType = Base.copy(
    titleLarge = Base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    titleMedium = Base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    titleSmall = Base.titleSmall.copy(fontWeight = FontWeight.SemiBold),
    bodyLarge = Base.bodyLarge.copy(letterSpacing = 0.1.sp),
)

private fun TextStyle.mono() = copy(fontFamily = JetBrainsMono, letterSpacing = 0.sp)

/** Terminal sets every role in the one monospace face, a step smaller so lines keep their length. */
val TerminalType = Typography(
    displayLarge = Base.displayLarge.mono(),
    displayMedium = Base.displayMedium.mono(),
    displaySmall = Base.displaySmall.mono(),
    headlineLarge = Base.headlineLarge.mono(),
    headlineMedium = Base.headlineMedium.copy(fontSize = 26.sp, lineHeight = 34.sp).mono(),
    headlineSmall = Base.headlineSmall.mono(),
    titleLarge = Base.titleLarge.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold).mono(),
    titleMedium = Base.titleMedium.copy(fontWeight = FontWeight.Bold).mono(),
    titleSmall = Base.titleSmall.copy(fontWeight = FontWeight.Bold).mono(),
    bodyLarge = Base.bodyLarge.copy(fontSize = 15.sp, lineHeight = 22.sp).mono(),
    bodyMedium = Base.bodyMedium.copy(fontSize = 13.sp, lineHeight = 19.sp).mono(),
    bodySmall = Base.bodySmall.mono(),
    labelLarge = Base.labelLarge.copy(fontWeight = FontWeight.Bold).mono(),
    labelMedium = Base.labelMedium.mono(),
    labelSmall = Base.labelSmall.mono(),
)

val EverydayShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(BubbleRadius),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

val TerminalShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(4.dp),
    large = RoundedCornerShape(6.dp),
    extraLarge = RoundedCornerShape(8.dp),
)
