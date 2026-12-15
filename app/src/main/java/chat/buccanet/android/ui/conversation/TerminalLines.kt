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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import chat.buccanet.android.R
import chat.buccanet.android.ui.theme.Buccanet
import chat.buccanet.android.ui.theme.Spacing
import uniffi.buccanet_ffi.DeviceKind

private val TimeColumn = 50.dp

/** Who wrote a Terminal line: me in phosphor green, agents in cyan, everyone else in the ground's ink. */
@Composable
private fun inkOf(own: Boolean, kind: DeviceKind): Color = when {
    own -> Buccanet.accents.onOwnBubble
    kind == DeviceKind.AGENT -> Buccanet.accents.agentInk
    else -> MaterialTheme.colorScheme.onSurface
}

/**
 * A message in the Terminal preset: a timed line, the handle on the first line of a run, no bubble. My lines name
 * their state after the handle, and a refused one offers retry and discard under it.
 */
@Composable
fun TerminalMessage(row: MessageRow, time: String, myName: String, view: BubbleView) {
    val message = row.message
    val ink = inkOf(message.own, message.authorKind)
    val tick = message.tick()
    val shown = if (tick == Tick.PENDING) PENDING_TIME else time
    val handlers = view.handlers
    TimedLine(shown, Modifier.padding(top = if (row.firstInRun) Spacing.M else Spacing.XS)) {
        if (row.firstInRun || tick == Tick.FAILED) {
            val status = tick?.let { stringResource(it.word) }
            val profile = if (message.own) Modifier else authorProfile(message, handlers)
            HandleLine(if (message.own) myName else message.authorName, message.authorKind, ink, status, profile)
        }
        val muted = MaterialTheme.colorScheme.onSurfaceVariant
        val look = BubbleInk(ink, muted, Buccanet.accents.agentInk, if (message.own) view.own else view.theirs)
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.XXS)) {
            BubbleBody(message, "", tick = null, look, handlers)
        }
        if (message.reactions.isNotEmpty() && !message.deleted) {
            ReactionPills(message.reactions, onOpen = { handlers.onReactions(message) })
        }
        if (tick == Tick.FAILED) FailedActions({ handlers.onRetry(message) }, { handlers.onDiscard(message) })
    }
}

/** The time column of a line still on the phone. */
private const val PENDING_TIME = "··:··"

/**
 * An agent at work, as a running command: the step after ▶, then a block cursor, as in
 * `▶ drafting release notes…█`.
 */
@Composable
fun TerminalLiveLine(member: LiveMember) {
    val ink = inkOf(own = false, kind = member.kind)
    val command = member.step?.let(::terminalStep) ?: stringResource(R.string.conversation_terminal_working)
    TimedLine("", Modifier.padding(top = Spacing.M).testTag("live-line")) {
        HandleLine(member.name, member.kind, ink, status = null)
        Text(
            "▶ $command…$CURSOR",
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
        val column = Modifier.width(TimeColumn).padding(top = Spacing.XXS)
        Text(time, column, style = MaterialTheme.typography.labelMedium, color = muted)
        Box(Modifier.width(1.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outlineVariant))
        Column(Modifier.padding(start = Spacing.M), verticalArrangement = Arrangement.spacedBy(Spacing.XXS)) {
            content()
        }
    }
}

@Composable
private fun HandleLine(name: String, kind: DeviceKind, ink: Color, status: String?, modifier: Modifier = Modifier) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(handle(name)) }
            if (kind == DeviceKind.AGENT) append(" [ai]")
            if (status != null) withStyle(SpanStyle(color = muted)) { append("  $status") }
        },
        modifier,
        style = MaterialTheme.typography.bodyLarge,
        color = ink,
    )
}
