package chat.buccanet.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uniffi.buccanet_ffi.DeviceKind

/** People are round, agents are square: the shape says who is talking. */
@Composable
fun Avatar(name: String, kind: DeviceKind, size: Dp = 36.dp) {
    val agent = kind == DeviceKind.AGENT
    val color = if (agent) AgentBlue else Signal
    val initials = name.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }
    Box(
        modifier = Modifier.size(size).background(color.copy(alpha = 0.16f), if (agent) RoundedCornerShape(size / 4.5f) else CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(initials, color = color, fontWeight = FontWeight.SemiBold, fontSize = (size.value * 0.36f).sp, fontFamily = if (agent) FontFamily.Monospace else FontFamily.Default)
    }
}
