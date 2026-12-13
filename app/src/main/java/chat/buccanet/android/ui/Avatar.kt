package chat.buccanet.android.ui

import chat.buccanet.android.ui.theme.Optical
import chat.buccanet.android.ui.theme.Tint
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.ui.theme.Buccanet
import chat.buccanet.android.ui.theme.Spacing
import kotlin.math.abs
import uniffi.buccanet_ffi.DeviceKind

/** The smallest avatar that carries an AI badge. */
private val BadgeMinSize = 32.dp

/** The width of the ring around overlapping avatars, and the gap it keeps from the face. */
private val RingWidth = 2.dp

/** Sets the size of a person's initials as a share of the avatar's size, before snapping to the type scale. */
private const val INITIALS_SCALE = 0.38f

/**
 * Says who an avatar shows. The name gives a person's initials, the device id picks an agent's mark and hue, and
 * [photo] is the id of a profile photo.
 */
@Immutable
data class Face(val name: String, val kind: DeviceKind, val deviceId: String, val photo: String? = null)

/** Returns up to two initials of a name. */
fun initials(name: String): String =
    name.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }

/**
 * Draws a person as a round photo or as initials on a tinted circle, and an agent as a rounded square holding its
 * photo or its own mark and hue, with an AI badge from 32 dp. Avatars are decoration because the name next to them
 * carries the meaning. [ring] draws a border in the ground colour for avatars that overlap.
 */
@Composable
fun Avatar(face: Face, size: Dp = 40.dp, ring: Color? = null) {
    val photo = face.photo?.let { rememberPhoto(it) }
    Box(Modifier.size(size).clearAndSetSemantics {}) {
        if (face.kind == DeviceKind.AGENT) {
            AgentFace(face.deviceId, photo, size, ring)
        } else {
            PersonFace(face, photo, size, ring)
        }
    }
}

/**
 * The tint of a person, chosen from its id so it stays the same as members come and go or rename; their face and their
 * name in groups share it.
 */
@Composable
fun tintFor(id: String): Tint {
    val tints = Buccanet.accents.tints
    return tints[Math.floorMod(id.hashCode(), tints.size)]
}

@Composable
private fun PersonFace(face: Face, photo: ImageBitmap?, size: Dp, ring: Color?) {
    val name = face.name
    val tint = tintFor(face.deviceId)
    val outline = if (Buccanet.terminal) {
        Modifier.border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
    } else {
        Modifier
    }
    Box(
        Modifier.size(size).framed(CircleShape, ring).clip(CircleShape).background(tint.fill).then(outline),
        contentAlignment = Alignment.Center,
    ) {
        if (photo != null) {
            Photo(photo)
        } else {
            Text(initials(name), color = tint.ink, style = initialsStyle(size), maxLines = 1)
        }
    }
}

/**
 * Returns the type role whose size sits nearest to a share of the avatar's [size], set in the weight of the title
 * roles. The initials grow with the avatar and stay on the type scale. The avatar keeps its size at every text size,
 * so the initials drop the person's text scale and stay inside their circle; the name beside it carries the reading.
 */
@Composable
@ReadOnlyComposable
private fun initialsStyle(size: Dp): TextStyle {
    val type = MaterialTheme.typography
    val target = size.value * INITIALS_SCALE
    val scale = listOf(
        type.labelSmall, type.labelMedium, type.titleSmall, type.titleMedium, type.titleLarge, type.headlineSmall,
        type.headlineMedium, type.headlineLarge, type.displaySmall, type.displayMedium, type.displayLarge,
    )
    val role = scale.minBy { abs(it.fontSize.value - target) }
    val fontScale = LocalDensity.current.fontScale
    return role.copy(
        fontWeight = type.titleMedium.fontWeight,
        fontSize = role.fontSize / fontScale,
        lineHeight = role.lineHeight / fontScale,
    )
}

@Composable
private fun AgentFace(deviceId: String, photo: ImageBitmap?, size: Dp, ring: Color?) {
    val index = agentMarkIndex(deviceId)
    val hue = Buccanet.accents.agentHues[index]
    val shape = RoundedCornerShape(if (Buccanet.terminal) 4.dp else size * 0.3f)
    val outline = if (Buccanet.terminal) Modifier.border(1.dp, hue.ink, shape) else Modifier
    Box(Modifier.size(size)) {
        Box(
            Modifier.size(size).framed(shape, ring).clip(shape).background(hue.fill).then(outline),
            contentAlignment = Alignment.Center,
        ) {
            if (photo != null) {
                Photo(photo)
            } else {
                Icon(painterResource(AgentMarks[index]), null, Modifier.size(size * 0.58f), tint = hue.ink)
            }
        }
        if (size >= BadgeMinSize && !Buccanet.terminal) {
            AiBadge(Modifier.align(Alignment.BottomEnd).offset(x = Spacing.XS, y = Spacing.XS))
        }
    }
}

/** Fills the face with a profile photo, already square from the app that set it. */
@Composable
private fun Photo(bitmap: ImageBitmap) {
    Image(bitmap, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
}

/** Draws the small AI badge on an agent's avatar, ringed in the ground colour so it reads over the face. */
@Composable
private fun AiBadge(modifier: Modifier) {
    val accents = Buccanet.accents
    Text(
        stringResource(R.string.faces_ai),
        modifier.border(1.5.dp, MaterialTheme.colorScheme.background, CircleShape)
            .clip(CircleShape).background(accents.agentBadge).padding(horizontal = Spacing.XS),
        color = accents.onAgentBadge,
        style = MaterialTheme.typography.labelSmall,
    )
}

/** Draws the AI label next to an agent's name, a soft chip in Everyday and `[ai]` in Terminal. */
@Composable
fun AiLabel(modifier: Modifier = Modifier) {
    val accents = Buccanet.accents
    if (Buccanet.terminal) {
        Text(
            stringResource(R.string.faces_ai_command),
            modifier,
            color = accents.agentInk,
            style = MaterialTheme.typography.labelLarge,
        )
        return
    }
    Text(
        stringResource(R.string.faces_ai),
        modifier.clip(CircleShape).background(accents.agentBubble)
            .padding(horizontal = Spacing.S, vertical = Spacing.XXS),
        color = accents.agentInk,
        style = MaterialTheme.typography.labelMedium,
    )
}

private fun Modifier.framed(shape: Shape, ring: Color?): Modifier =
    if (ring == null) this else border(RingWidth, ring, shape).padding(RingWidth)

/** Draws a small overlapping row of faces, as the conversation header shows a room's members. */
@Composable
fun FaceStack(faces: List<Face>, size: Dp = 30.dp) {
    val ground = MaterialTheme.colorScheme.background
    Row(horizontalArrangement = Arrangement.spacedBy(-Optical.faceStackOverlap(size, RingWidth))) {
        faces.take(4).forEach { face -> Avatar(face, size, ring = ground) }
    }
}
