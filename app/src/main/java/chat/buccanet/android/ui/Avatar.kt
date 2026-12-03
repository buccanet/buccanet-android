package chat.buccanet.android.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import chat.buccanet.android.ui.theme.Buccanet
import uniffi.buccanet_ffi.DeviceKind

/**
 * Who an avatar shows: the name gives a person's initials, the device id picks an agent's mark and
 * hue, and [photo] is the id of a profile photo.
 */
@Immutable
data class Face(val name: String, val kind: DeviceKind, val deviceId: String, val photo: String? = null)

/** Up to two initials of a name. */
fun initials(name: String): String =
    name.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }

/**
 * People are a round photo, or initials on a tinted circle; agents are a rounded square holding
 * their photo or their own mark and hue and, from 32 dp, an AI badge. Avatars are decoration: the
 * name next to them carries the meaning. [ring] draws a border in the ground colour, for avatars
 * that overlap.
 */
@Composable
fun Avatar(face: Face, size: Dp = 40.dp, ring: Color? = null) {
    val photo = face.photo?.let { rememberPhoto(it) }
    Box(Modifier.size(size).clearAndSetSemantics {}) {
        if (face.kind == DeviceKind.AGENT) AgentFace(face.deviceId, photo, size, ring) else PersonFace(face.name, photo, size, ring)
    }
}

@Composable
private fun PersonFace(name: String, photo: ImageBitmap?, size: Dp, ring: Color?) {
    val tints = Buccanet.accents.tints
    val tint = tints[Math.floorMod(name.hashCode(), tints.size)]
    val outline = if (Buccanet.terminal) Modifier.border(1.dp, MaterialTheme.colorScheme.outline, CircleShape) else Modifier
    Box(
        Modifier.size(size).framed(CircleShape, ring).clip(CircleShape).background(tint.fill).then(outline),
        contentAlignment = Alignment.Center,
    ) {
        if (photo != null) {
            Photo(photo)
        } else {
            Text(initials(name), color = tint.ink, fontWeight = FontWeight.SemiBold, fontSize = (size.value * 0.38f).sp, maxLines = 1)
        }
    }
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
        if (size >= 32.dp && !Buccanet.terminal) {
            AiBadge(Modifier.align(Alignment.BottomEnd).offset(x = 4.dp, y = 4.dp))
        }
    }
}

/** A profile photo filling its face, already square from the app that set it. */
@Composable
private fun Photo(bitmap: ImageBitmap) {
    Image(bitmap, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
}

/** The small AI badge on an agent's avatar, ringed in the ground colour so it reads over the face. */
@Composable
private fun AiBadge(modifier: Modifier) {
    val accents = Buccanet.accents
    Text(
        "AI",
        modifier.border(1.5.dp, MaterialTheme.colorScheme.background, CircleShape)
            .clip(CircleShape).background(accents.agentBadge).padding(horizontal = 5.dp),
        color = accents.onAgentBadge,
        fontSize = 10.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Bold,
    )
}

/** The AI label next to an agent's name: a soft chip in Everyday, `[ai]` in Terminal. */
@Composable
fun AiLabel(modifier: Modifier = Modifier) {
    val accents = Buccanet.accents
    if (Buccanet.terminal) {
        Text("[ai]", modifier, color = accents.agentInk, style = MaterialTheme.typography.labelLarge)
        return
    }
    Text(
        "AI",
        modifier.clip(CircleShape).background(accents.agentBubble).padding(horizontal = 7.dp, vertical = 1.dp),
        color = accents.agentInk,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
    )
}

private fun Modifier.framed(shape: Shape, ring: Color?): Modifier =
    if (ring == null) this else border(2.dp, ring, shape).padding(2.dp)

/** A small overlapping row of faces, as the conversation header shows a room's members. */
@Composable
fun FaceStack(faces: List<Face>, size: Dp = 30.dp) {
    val ground = MaterialTheme.colorScheme.background
    Row(horizontalArrangement = Arrangement.spacedBy(-size / 4)) {
        faces.take(4).forEach { face -> Avatar(face, size, ring = ground) }
    }
}
