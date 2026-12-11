package chat.buccanet.android.ui.conversation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.ui.Avatar
import chat.buccanet.android.ui.DismissJoin
import chat.buccanet.android.ui.JoinAnswers
import chat.buccanet.android.ui.JoinError
import chat.buccanet.android.ui.WaitingForAdmin
import chat.buccanet.android.ui.face
import chat.buccanet.android.ui.rememberJoinDecision
import chat.buccanet.android.ui.theme.Buccanet
import chat.buccanet.android.ui.theme.Spacing
import uniffi.buccanet_ffi.PendingJoin

private const val SHOWN = 2

/** The avatar of an Everyday card. */
private val CardAvatar = 44.dp

/** The person add mark that opens a Terminal line; the answers line up with the text beside it. */
private val TerminalMark = 20.dp

/**
 * The people asking to join this room, at the top of the conversation. Two cards at most; the rest
 * wait in the members sheet, which the last line opens. A closed card stays hidden for the session.
 */
@Composable
fun JoinRequestCards(session: Session, waiting: List<PendingJoin>, onMore: () -> Unit) {
    if (waiting.isEmpty()) return
    Column(
        Modifier.padding(horizontal = Spacing.M, vertical = Spacing.S),
        verticalArrangement = Arrangement.spacedBy(Spacing.S),
    ) {
        waiting.take(SHOWN).forEach { request ->
            val dismiss = { session.dismissJoin(request.requestId) }
            if (Buccanet.terminal) TerminalJoinLine(session, request, dismiss) else JoinCard(session, request, dismiss)
        }
        if (waiting.size > SHOWN) {
            val more = waiting.size - SHOWN
            TextButton(onClick = onMore) {
                Text(pluralStringResource(R.plurals.join_requests_more_waiting, more, more))
            }
        }
    }
}

@Composable
private fun JoinCard(session: Session, request: PendingJoin, onDismiss: () -> Unit) {
    val decision = rememberJoinDecision(session, request)
    Surface(
        color = Buccanet.accents.joinCard,
        shape = MaterialTheme.shapes.large,
        shadowElevation = 3.dp,
        modifier = Modifier.fillMaxWidth().testTag("join-request"),
    ) {
        // The answers take the card's whole width, so Let them in stays on one line.
        Column(
            Modifier.padding(start = Spacing.L, top = Spacing.L, end = Spacing.XXS, bottom = Spacing.L),
            verticalArrangement = Arrangement.spacedBy(Spacing.M),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.M)) {
                Avatar(request.face(), CardAvatar)
                Column(
                    Modifier.weight(1f).padding(top = Spacing.XXS),
                    verticalArrangement = Arrangement.spacedBy(Spacing.XXS),
                ) {
                    Text(
                        stringResource(R.string.join_requests_would_like_to_join, request.name),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    WaitingForAdmin()
                }
                // The close button rises into the card's top padding, so its mark sits level with the name.
                DismissJoin(onDismiss, Modifier.offset(y = -Spacing.M))
            }
            JoinAnswers(decision, Modifier.align(Alignment.End).padding(end = Spacing.M))
            JoinError(decision)
        }
    }
}

@Composable
private fun TerminalJoinLine(session: Session, request: PendingJoin, onDismiss: () -> Unit) {
    val decision = rememberJoinDecision(session, request)
    val colors = MaterialTheme.colorScheme
    Surface(
        color = Buccanet.accents.joinCard,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth().testTag("join-request"),
    ) {
        Column(
            Modifier.padding(start = Spacing.M, bottom = Spacing.M),
            verticalArrangement = Arrangement.spacedBy(Spacing.S),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.S),
            ) {
                val mark = painterResource(R.drawable.ic_person_add)
                Icon(mark, null, Modifier.size(TerminalMark), tint = colors.primary)
                Column(Modifier.weight(1f).padding(top = Spacing.M)) {
                    Text(wantsToJoin(request.name), style = MaterialTheme.typography.bodyLarge)
                    WaitingForAdmin()
                }
                DismissJoin(onDismiss, Modifier.align(Alignment.Top))
            }
            JoinAnswers(decision, Modifier.padding(start = TerminalMark + Spacing.S))
            JoinError(decision)
        }
    }
}

/** The Terminal line `maya wants to join`, with the handle set bold in the preset's green. */
@Composable
private fun wantsToJoin(name: String): AnnotatedString {
    val template = stringResource(R.string.join_requests_wants_to_join)
    val (before, after) = template.split(NAME_ARGUMENT, limit = 2).let { it.first() to it.getOrElse(1) { "" } }
    val emphasis = SpanStyle(color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
    return buildAnnotatedString {
        append(before)
        withStyle(emphasis) { append(handle(name)) }
        append(after)
    }
}

/** The placeholder of the name in a format string, where the styled handle goes. */
private const val NAME_ARGUMENT = "%1\$s"
