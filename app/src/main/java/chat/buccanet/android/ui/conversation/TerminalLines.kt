package chat.buccanet.android.ui.conversation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import chat.buccanet.android.ui.clockTime
import chat.buccanet.android.ui.theme.Buccanet
import java.time.ZoneId
import uniffi.buccanet_ffi.DeviceKind

private val TimeColumn = 50.dp

/** Who wrote a Terminal line: me in phosphor green, agents in cyan, everyone else in the ground's ink. */
@Composable
private fun inkOf(own: Boolean, kind: DeviceKind): Color = when {
    own -> Buccanet.accents.onOwnBubble
    kind == DeviceKind.AGENT -> Buccanet.accents.agentInk
    else -> MaterialTheme.colorScheme.onSurface
}

/** A message in the Terminal preset: a timed line, the handle on the first line of a run, no bubble. */
@Composable
fun TerminalMessage(row: MessageRow, readUpTo: ULong, myName: String) {
    val message = row.message
    val ink = inkOf(message.own, message.authorKind)
    val time = if (message.shared) "shared" else clockTime(message.at, ZoneId.systemDefault(), twentyFour = true)
    val status = when {
        !message.own -> null
        message.seq <= readUpTo -> "read"
        else -> "sent"
    }
    TimedLine(time, Modifier.padding(top = if (row.firstInRun) 14.dp else 4.dp)) {
        if (row.firstInRun) {
            HandleLine(if (message.own) myName else message.authorName, message.authorKind, ink, status)
        }
        Text(
            message.text,
            style = MaterialTheme.typography.bodyLarge,
            color = if (message.unreadable) MaterialTheme.colorScheme.onSurfaceVariant else ink,
            fontStyle = if (message.unreadable) FontStyle.Italic else FontStyle.Normal,
        )
    }
}

/** A text the relay has not taken yet. */
@Composable
fun TerminalSending(text: String, myName: String) {
    TimedLine("··:··", Modifier.padding(top = 14.dp)) {
        HandleLine(myName, DeviceKind.HUMAN, Buccanet.accents.onOwnBubble, "sending")
        Text(text, style = MaterialTheme.typography.bodyLarge, color = Buccanet.accents.onOwnBubble)
    }
}

/**
 * An agent at work or someone typing, as a running command: the step after ▶, then a block
 * cursor, as in `▶ drafting release notes…█`.
 */
@Composable
fun TerminalLiveLine(member: LiveMember) {
    val ink = inkOf(own = false, kind = member.kind)
    TimedLine("", Modifier.padding(top = 14.dp).testTag("live-line")) {
        HandleLine(member.name, member.kind, ink, status = null)
        Text(
            "▶ " + member.command() + "…" + CURSOR,
            style = MaterialTheme.typography.bodyLarge,
            color = ink,
        )
    }
}

/** A full block, one cell wide in the monospace face. */
private const val CURSOR = "█"

@Composable
private fun TimedLine(time: String, modifier: Modifier, content: @Composable () -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        val column = Modifier.width(TimeColumn).padding(top = 2.dp)
        Text(time, column, style = MaterialTheme.typography.labelMedium, color = muted)
        Box(Modifier.width(1.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outlineVariant))
        Column(Modifier.padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) { content() }
    }
}

@Composable
private fun HandleLine(name: String, kind: DeviceKind, ink: Color, status: String?) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(handle(name)) }
            if (kind == DeviceKind.AGENT) append(" [ai]")
            if (status != null) withStyle(SpanStyle(color = muted)) { append("  $status") }
        },
        style = MaterialTheme.typography.bodyLarge,
        color = ink,
    )
}
