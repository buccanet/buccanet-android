package chat.buccanet.android.ui.conversation

import chat.buccanet.android.ui.tintFor
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.ui.AiLabel
import chat.buccanet.android.ui.Avatar
import chat.buccanet.android.ui.Face
import chat.buccanet.android.ui.theme.Buccanet
import chat.buccanet.android.ui.theme.BubbleRadius
import chat.buccanet.android.ui.theme.BubbleTailRadius
import chat.buccanet.android.ui.theme.Spacing
import chat.buccanet.android.ui.wallpaper.LocalRoomLook
import uniffi.buccanet_ffi.ChatMessage
import uniffi.buccanet_ffi.DeviceKind

private val AvatarSize = 36.dp
private val LiveAvatarSize = 28.dp
private val AvatarGap = Spacing.S

/** Space above a message: tight inside a run, wider where another sender starts. */
fun gapAbove(firstInRun: Boolean): Dp = if (firstInRun) Spacing.M else Spacing.XXS

/** A bubble keeps its round corners, except a smaller one on the sender's side under the last of a run. */
private fun bubbleShape(own: Boolean, lastInRun: Boolean): RoundedCornerShape {
    val tail = if (lastInRun) BubbleTailRadius else BubbleRadius
    return if (own) {
        RoundedCornerShape(BubbleRadius, BubbleRadius, tail, BubbleRadius)
    } else {
        RoundedCornerShape(BubbleRadius, BubbleRadius, BubbleRadius, tail)
    }
}

/** What a bubble shows at its foot: the time, or Shared for a message of a history share. */
@Composable
fun bubbleTime(message: ChatMessage, clock: String): String =
    if (message.shared) stringResource(R.string.conversation_shared) else clock

/** What every bubble of a room draws with: the gestures' handlers and the text looks of mine and the others'. */
class BubbleView(val handlers: MessageHandlers, val own: TextLook, val theirs: TextLook)

/** A message in the Everyday preset: mine on the right in green, the others on the left beside their avatar. */
@Composable
fun EverydayMessage(row: MessageRow, author: Face, time: String, cap: Dp, view: BubbleView) {
    val message = row.message
    if (message.own) {
        OwnBubble(row, time, cap, view)
        return
    }
    val agent = message.authorKind == DeviceKind.AGENT
    val profile = authorProfile(message, view.handlers)
    Row(Modifier.fillMaxWidth().padding(top = gapAbove(row.firstInRun))) {
        if (row.firstInRun) {
            Box(profile.testTag("author-avatar")) { Avatar(author, AvatarSize) }
        } else {
            Spacer(Modifier.width(AvatarSize))
        }
        Spacer(Modifier.width(AvatarGap))
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.XS)) {
            if (row.firstInRun) AuthorLine(message.authorName, agent, message.senderDeviceId, profile)
            val accents = Buccanet.accents
            val colors = MaterialTheme.colorScheme
            val ink = BubbleInk(colors.onSurface, colors.onSurfaceVariant, colors.primary, view.theirs)
            Bubble(if (agent) accents.agentBubble else accents.theirBubble, bubbleShape(false, row.lastInRun), cap) {
                BubbleBody(message, time, tick = null, ink, view.handlers)
            }
            Reactions(message, view.handlers)
        }
    }
}

/** My message: its time and tick inside the bubble, and Retry and Discard under it once the relay refused it. */
@Composable
private fun OwnBubble(row: MessageRow, time: String, cap: Dp, view: BubbleView) {
    val message = row.message
    val accents = Buccanet.accents
    val tick = message.tick()
    // A bubble colour the person chose for this room replaces the preset's, with the ink that reads on it.
    val look = LocalRoomLook.current
    val fill = look?.ownBubble ?: accents.ownBubble
    val onFill = look?.onOwnBubble ?: accents.onOwnBubble
    Column(Modifier.fillMaxWidth().padding(top = gapAbove(row.firstInRun)), horizontalAlignment = Alignment.End) {
        Bubble(fill, bubbleShape(own = true, lastInRun = row.lastInRun), cap) {
            val ink = BubbleInk(onFill, look?.ownMeta ?: accents.ownMeta, onFill, view.own)
            BubbleBody(message, time, tick, ink, view.handlers)
        }
        Reactions(message, view.handlers)
        if (tick == Tick.FAILED) FailedActions({ view.handlers.onRetry(message) }, { view.handlers.onDiscard(message) })
    }
}

/** The pills of a message's reactions, tucked under its bubble. */
@Composable
private fun Reactions(message: ChatMessage, handlers: MessageHandlers) {
    if (message.reactions.isEmpty() || message.deleted) return
    ReactionPills(
        message.reactions,
        onOpen = { handlers.onReactions(message) },
        Modifier.offset(y = -Spacing.XS).padding(horizontal = Spacing.S),
    )
}

@Composable
private fun Bubble(color: Color, shape: RoundedCornerShape, cap: Dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.widthIn(max = cap).background(color, shape)
            .padding(start = Spacing.M, end = Spacing.M, top = Spacing.S, bottom = Spacing.XS),
        verticalArrangement = Arrangement.spacedBy(Spacing.XS),
    ) { content() }
}

/** A tap on an author's avatar or name opens that member's profile, as in a group on WhatsApp. */
@Composable
fun authorProfile(message: ChatMessage, handlers: MessageHandlers): Modifier {
    val label = stringResource(R.string.members_open_profile, message.authorName)
    return Modifier.clickable(onClickLabel = label, role = Role.Button) { handlers.onMention(message.senderDeviceId) }
}

@Composable
private fun AuthorLine(name: String, agent: Boolean, deviceId: String, profile: Modifier) {
    val color = if (agent) Buccanet.accents.agentInk else tintFor(deviceId).ink
    Row(
        profile.testTag("author-name"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.S),
    ) {
        Text(name, style = MaterialTheme.typography.titleSmall, color = color, maxLines = 1)
        if (agent) AiLabel()
    }
}

/** What a live member's line says: `Claude · Drafting release notes` once an agent names its step. */
@Composable
fun liveStatus(member: LiveMember): String = when {
    member.step != null -> stringResource(R.string.conversation_live_step, member.name, member.step)
    member.working -> stringResource(R.string.conversation_live_working, member.name)
    else -> stringResource(R.string.conversation_live_typing, member.name)
}

/** An agent at work, at the foot of the conversation, with the step it names. */
@Composable
fun EverydayLiveLine(member: LiveMember) {
    val accents = Buccanet.accents
    val agent = member.kind == DeviceKind.AGENT
    val ink = if (agent) accents.agentInk else MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth().padding(top = Spacing.S), verticalAlignment = Alignment.CenterVertically) {
        Avatar(member.face(), LiveAvatarSize)
        Spacer(Modifier.width(AvatarSize - LiveAvatarSize + AvatarGap))
        Row(
            Modifier.weight(1f, fill = false)
                .background(if (agent) accents.agentBubble else accents.theirBubble, CircleShape)
                .padding(horizontal = Spacing.M, vertical = Spacing.S).testTag("live-line"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.S),
        ) {
            CircularProgressIndicator(Modifier.size(12.dp), color = ink, strokeWidth = 1.5.dp)
            Text(
                liveStatus(member),
                style = MaterialTheme.typography.labelLarge,
                color = ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
