package chat.buccanet.android.ui.conversation

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.ui.AiLabel
import chat.buccanet.android.ui.Avatar
import chat.buccanet.android.ui.Face
import chat.buccanet.android.ui.clockTime
import chat.buccanet.android.ui.theme.Buccanet
import chat.buccanet.android.ui.theme.BubbleRadius
import chat.buccanet.android.ui.theme.BubbleTailRadius
import java.time.ZoneId
import uniffi.buccanet_ffi.DeviceKind

private val AvatarSize = 36.dp
private val AvatarGap = 10.dp

/** Space above a message: tight inside a run, wider where another sender starts. */
fun gapAbove(firstInRun: Boolean): Dp = if (firstInRun) 14.dp else 2.dp

/** A bubble keeps its round corners, except a smaller one on the sender's side under the last of a run. */
private fun bubbleShape(own: Boolean, lastInRun: Boolean): RoundedCornerShape {
    val tail = if (lastInRun) BubbleTailRadius else BubbleRadius
    return if (own) RoundedCornerShape(BubbleRadius, BubbleRadius, tail, BubbleRadius)
    else RoundedCornerShape(BubbleRadius, BubbleRadius, BubbleRadius, tail)
}

/** A message in the Everyday preset: mine on the right in green, the others on the left beside their avatar. */
@Composable
fun EverydayMessage(row: MessageRow, author: Face, readUpTo: ULong, cap: Dp) {
    val message = row.message
    val time = if (message.shared) "Shared" else clockTime(message.at, ZoneId.systemDefault(), twentyFour = false)
    if (message.own) {
        val read = message.seq <= readUpTo
        val meta = BubbleMeta(time, if (read) Delivery.READ else Delivery.SENT)
        OwnBubble(message.text, meta, row.lastInRun, cap, Modifier.padding(top = gapAbove(row.firstInRun)))
        return
    }
    val agent = message.authorKind == DeviceKind.AGENT
    Row(Modifier.fillMaxWidth().padding(top = gapAbove(row.firstInRun))) {
        if (row.firstInRun) Avatar(author, AvatarSize) else Spacer(Modifier.width(AvatarSize))
        Spacer(Modifier.width(AvatarGap))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (row.firstInRun) AuthorLine(message.authorName, agent)
            val accents = Buccanet.accents
            Bubble(
                color = if (agent) accents.agentBubble else accents.theirBubble,
                shape = bubbleShape(own = false, lastInRun = row.lastInRun),
                cap = cap,
            ) {
                val colors = MaterialTheme.colorScheme
                BubbleText(message.text, colors.onSurface, message.unreadable, Modifier.align(Alignment.Start))
                Text(time, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
        }
    }
}

/** Where my text is: on its way, taken by the relay, or read by someone else. */
enum class Delivery(@param:DrawableRes val icon: Int, val label: String) {
    SENDING(R.drawable.ic_schedule, "Sending"),
    SENT(R.drawable.ic_check, "Sent"),
    READ(R.drawable.ic_check_all, "Read"),
}

/** The foot of my bubble: its time, empty while sending, and where the text is. */
class BubbleMeta(val time: String, val delivery: Delivery)

@Composable
fun OwnBubble(text: String, meta: BubbleMeta, lastInRun: Boolean, cap: Dp, modifier: Modifier = Modifier) {
    val accents = Buccanet.accents
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Bubble(accents.ownBubble, bubbleShape(own = true, lastInRun = lastInRun), cap) {
            BubbleText(text, accents.onOwnBubble, unreadable = false, Modifier.align(Alignment.Start))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (meta.time.isNotEmpty()) {
                    Text(meta.time, style = MaterialTheme.typography.labelSmall, color = accents.ownMeta)
                }
                val delivery = meta.delivery
                Icon(painterResource(delivery.icon), delivery.label, Modifier.size(15.dp), tint = accents.ownMeta)
            }
        }
    }
}

@Composable
private fun Bubble(color: Color, shape: RoundedCornerShape, cap: Dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.widthIn(max = cap).background(color, shape)
            .padding(start = 14.dp, end = 12.dp, top = 8.dp, bottom = 6.dp),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(2.dp),
        content = content,
    )
}

/**
 * The text of a bubble, aligned to its start while the time sits at its end. A message this phone
 * could not decrypt reads as a dimmed notice.
 */
@Composable
private fun BubbleText(text: String, color: Color, unreadable: Boolean, modifier: Modifier) {
    Text(
        text,
        modifier,
        style = MaterialTheme.typography.bodyLarge,
        color = if (unreadable) MaterialTheme.colorScheme.onSurfaceVariant else color,
        fontStyle = if (unreadable) FontStyle.Italic else FontStyle.Normal,
    )
}

@Composable
private fun AuthorLine(name: String, agent: Boolean) {
    val color = if (agent) Buccanet.accents.agentInk else MaterialTheme.colorScheme.onSurface
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(name, style = MaterialTheme.typography.titleSmall, color = color, maxLines = 1)
        if (agent) AiLabel()
    }
}

/** An agent at work or someone typing, at the foot of the conversation, with the step an agent names. */
@Composable
fun EverydayLiveLine(member: LiveMember) {
    val accents = Buccanet.accents
    val agent = member.kind == DeviceKind.AGENT
    val ink = if (agent) accents.agentInk else MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Avatar(member.face(), 28.dp)
        Spacer(Modifier.width(AvatarSize - 28.dp + AvatarGap))
        Row(
            Modifier.weight(1f, fill = false)
                .background(if (agent) accents.agentBubble else accents.theirBubble, CircleShape)
                .padding(horizontal = 12.dp, vertical = 7.dp).testTag("live-line"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CircularProgressIndicator(Modifier.size(12.dp), color = ink, strokeWidth = 1.5.dp)
            Text(
                member.status(),
                style = MaterialTheme.typography.labelLarge,
                color = ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
