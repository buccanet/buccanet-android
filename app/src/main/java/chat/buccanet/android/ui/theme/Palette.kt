package chat.buccanet.android.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/** An avatar's colours: a soft fill and the ink of the initials or of the agent mark on it. */
data class Tint(val fill: Color, val ink: Color)

/** The colours Material has no role for: bubbles, agents, the join card and avatars. */
data class Accents(
    /** The fresh green of the main action and of my bubbles. */
    val action: Color,
    val onAction: Color,
    val ownBubble: Color,
    val onOwnBubble: Color,
    /** The time and ticks inside my bubble. */
    val ownMeta: Color,
    /** The two ticks of a text every other member read. */
    val readMeta: Color,
    /** Something done and confirmed, as a verified safety number: the success state of the design system. */
    val success: Color,
    val theirBubble: Color,
    val agentBubble: Color,
    /** Agent text: names, the AI label and the working line. */
    val agentInk: Color,
    val agentBadge: Color,
    val onAgentBadge: Color,
    val joinCard: Color,
    val tints: List<Tint>,
    /** agentHue0 to agentHue7: the face of each agent, at the index of its mark in AgentMarks. */
    val agentHues: List<Tint>,
    /** A QR code: dark modules on a light tile in every preset, the polarity camera scanners read. */
    val code: Tint,
)

/** One preset's colours: the Material roles and the accents. */
class Palette(val scheme: ColorScheme, val accents: Accents)

private val Green = Color(0xFF8DC21F)
private val GreenInk = Color(0xFF172100)
private val GreenMeta = Color(0xFF2E3D05)
private val ReadBlue = Color(0xFF0842A0)

/** Violet, amber, teal, orange, blue, pink, sky and indigo, under the eight agent marks. */
private val EverydayLightAgentHues = listOf(
    Tint(Color(0xFFEDE4FF), Color(0xFF7246E8)),
    Tint(Color(0xFFFFF0C2), Color(0xFF9A6A00)),
    Tint(Color(0xFFD5F3EC), Color(0xFF0B7F69)),
    Tint(Color(0xFFFFE3D3), Color(0xFFD24E14)),
    Tint(Color(0xFFDCEBFF), Color(0xFF2F7CF6)),
    Tint(Color(0xFFFDE0EF), Color(0xFFC02A72)),
    Tint(Color(0xFFD6F1FB), Color(0xFF087DA3)),
    Tint(Color(0xFFE2E5FF), Color(0xFF4655CC)),
)

private val EverydayDarkAgentHues = listOf(
    Tint(Color(0xFF2F2647), Color(0xFFC4AEFF)),
    Tint(Color(0xFF3A3016), Color(0xFFF2C14E)),
    Tint(Color(0xFF173A33), Color(0xFF6FD8BF)),
    Tint(Color(0xFF42271A), Color(0xFFFF9E6E)),
    Tint(Color(0xFF22324A), Color(0xFF8DB8FF)),
    Tint(Color(0xFF41213A), Color(0xFFF59CC8)),
    Tint(Color(0xFF163742), Color(0xFF74D3F2)),
    Tint(Color(0xFF262B4D), Color(0xFFA9B3FF)),
)

private val TerminalAgentHues = listOf(
    Tint(Color(0xFF1A1426), Color(0xFFB79CFF)),
    Tint(Color(0xFF221C0A), Color(0xFFF5C542)),
    Tint(Color(0xFF0B211C), Color(0xFF4FD6B4)),
    Tint(Color(0xFF26140B), Color(0xFFFF8A4C)),
    Tint(Color(0xFF0E1A2A), Color(0xFF6FA8FF)),
    Tint(Color(0xFF24101C), Color(0xFFFF7DBA)),
    Tint(Color(0xFF0E2226), Color(0xFF5ED3E6)),
    Tint(Color(0xFF14172A), Color(0xFF9AA5FF)),
)

/** Its background is also res/values/colors.xml ground_everyday, the window drawn before Compose. */
val EverydayLight = Palette(
    scheme = lightColorScheme(
        primary = Color(0xFF3F6A00),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFDDF0B0),
        onPrimaryContainer = Color(0xFF1C2B00),
        secondary = Color(0xFF586249),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFE4EDD0),
        onSecondaryContainer = Color(0xFF1B2310),
        background = Color(0xFFFFFFFF),
        onBackground = Color(0xFF1D1D1B),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF1D1D1B),
        surfaceVariant = Color(0xFFEFEFED),
        onSurfaceVariant = Color(0xFF5C5C58),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF7F7F5),
        surfaceContainer = Color(0xFFF2F2F0),
        surfaceContainerHigh = Color(0xFFECECEA),
        surfaceContainerHighest = Color(0xFFE6E6E3),
        outline = Color(0xFF85857F),
        outlineVariant = Color(0xFFD9D9D5),
        error = Color(0xFFB3261E),
        onError = Color(0xFFFFFFFF),
        inverseSurface = Color(0xFF30302E),
        inverseOnSurface = Color(0xFFF3F3F0),
        inversePrimary = Green,
    ),
    accents = Accents(
        action = Green,
        onAction = GreenInk,
        ownBubble = Green,
        onOwnBubble = GreenInk,
        ownMeta = GreenMeta,
        readMeta = ReadBlue,
        success = Color(0xFF1E7A34),
        theirBubble = Color(0xFFF0F0EE),
        agentBubble = Color(0xFFDCEBFF),
        agentInk = Color(0xFF1D5FC9),
        agentBadge = Color(0xFF1D5FC9),
        onAgentBadge = Color(0xFFFFFFFF),
        joinCard = Color(0xFFF1F8E4),
        tints = listOf(
            Tint(Color(0xFFE4F2C7), Color(0xFF3B5A00)),
            Tint(Color(0xFFFDE8C8), Color(0xFF7A4600)),
            Tint(Color(0xFFFADDE0), Color(0xFF8C2A36)),
            Tint(Color(0xFFE8E1F9), Color(0xFF4E3A8E)),
            Tint(Color(0xFFD4F1EB), Color(0xFF135E52)),
            Tint(Color(0xFFEDE5D8), Color(0xFF5A4527)),
        ),
        agentHues = EverydayLightAgentHues,
        code = Tint(Color(0xFFFFFFFF), Color(0xFF1D1D1B)),
    ),
)

/** Its background is also res/values-night/colors.xml ground_everyday. */
val EverydayDark = Palette(
    scheme = darkColorScheme(
        primary = Green,
        onPrimary = GreenInk,
        primaryContainer = Color(0xFF3A5200),
        onPrimaryContainer = Color(0xFFD6F2A0),
        secondary = Color(0xFFC0CAAA),
        onSecondary = Color(0xFF2A331C),
        secondaryContainer = Color(0xFF39402B),
        onSecondaryContainer = Color(0xFFDDE7C4),
        background = Color(0xFF1A1716),
        onBackground = Color(0xFFF3EFEE),
        surface = Color(0xFF1A1716),
        onSurface = Color(0xFFF3EFEE),
        surfaceVariant = Color(0xFF2E2928),
        onSurfaceVariant = Color(0xFFBBB3B0),
        surfaceContainerLowest = Color(0xFF141211),
        surfaceContainerLow = Color(0xFF1F1C1B),
        surfaceContainer = Color(0xFF252120),
        surfaceContainerHigh = Color(0xFF2E2A29),
        surfaceContainerHighest = Color(0xFF38332F),
        outline = Color(0xFF8E8582),
        outlineVariant = Color(0xFF45403D),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        inverseSurface = Color(0xFFF3EFEE),
        inverseOnSurface = Color(0xFF2E2A29),
        inversePrimary = Color(0xFF3F6A00),
    ),
    accents = Accents(
        action = Green,
        onAction = GreenInk,
        ownBubble = Green,
        onOwnBubble = GreenInk,
        ownMeta = GreenMeta,
        readMeta = ReadBlue,
        success = Color(0xFF7BD389),
        theirBubble = Color(0xFF332D2B),
        agentBubble = Color(0xFF22324A),
        agentInk = Color(0xFFA8C8FF),
        agentBadge = Color(0xFF8DB8FF),
        onAgentBadge = Color(0xFF0B1E3D),
        joinCard = Color(0xFF2A2523),
        tints = listOf(
            Tint(Color(0xFF33421A), Color(0xFFC8E68F)),
            Tint(Color(0xFF4A3518), Color(0xFFF5C98A)),
            Tint(Color(0xFF4B2429), Color(0xFFF4B4BC)),
            Tint(Color(0xFF352C52), Color(0xFFCFC2F7)),
            Tint(Color(0xFF173F39), Color(0xFF96E0D2)),
            Tint(Color(0xFF3D3428), Color(0xFFE1CFB2)),
        ),
        agentHues = EverydayDarkAgentHues,
        code = Tint(Color(0xFFF3EFEE), Color(0xFF1A1716)),
    ),
)

private val Phosphor = Color(0xFF9BD20F)
private val Cyan = Color(0xFF5ED3E6)

/** Terminal's ground, also res/values/colors.xml ground_terminal. */
private val Ground = Color(0xFF0A0C0A)
private val Ink = Color(0xFFE2E7DA)

val Terminal = Palette(
    scheme = darkColorScheme(
        primary = Phosphor,
        onPrimary = Ground,
        primaryContainer = Color(0xFF1D2A06),
        onPrimaryContainer = Color(0xFFC9F06A),
        secondary = Phosphor,
        onSecondary = Ground,
        secondaryContainer = Color(0xFF1D2A06),
        onSecondaryContainer = Color(0xFFC9F06A),
        tertiary = Cyan,
        onTertiary = Color(0xFF001F24),
        background = Ground,
        onBackground = Ink,
        surface = Ground,
        onSurface = Ink,
        surfaceVariant = Color(0xFF161A16),
        onSurfaceVariant = Color(0xFF8F988B),
        surfaceContainerLowest = Color(0xFF070807),
        surfaceContainerLow = Color(0xFF0F120F),
        surfaceContainer = Color(0xFF131713),
        surfaceContainerHigh = Color(0xFF181D18),
        surfaceContainerHighest = Color(0xFF1F251F),
        outline = Color(0xFF59644F),
        outlineVariant = Color(0xFF262C25),
        error = Color(0xFFFF7A6B),
        onError = Color(0xFF2A0500),
        inverseSurface = Ink,
        inverseOnSurface = Ground,
        inversePrimary = Color(0xFF3F6A00),
    ),
    accents = Accents(
        action = Phosphor,
        onAction = Ground,
        ownBubble = Ground,
        onOwnBubble = Phosphor,
        ownMeta = Color(0xFF8F988B),
        readMeta = Cyan,
        success = Phosphor,
        theirBubble = Ground,
        agentBubble = Color(0xFF0E2226),
        agentInk = Cyan,
        agentBadge = Cyan,
        onAgentBadge = Color(0xFF001F24),
        joinCard = Color(0xFF10170A),
        tints = listOf(Tint(Color(0xFF131713), Ink)),
        agentHues = TerminalAgentHues,
        code = Tint(Ink, Ground),
    ),
)
