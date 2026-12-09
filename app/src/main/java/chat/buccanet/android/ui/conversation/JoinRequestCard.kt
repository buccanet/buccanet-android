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
import chat.buccanet.android.ui.WAITING_FOR_ADMIN
import chat.buccanet.android.ui.face
import chat.buccanet.android.ui.rememberJoinDecision
import chat.buccanet.android.ui.theme.Buccanet
import uniffi.buccanet_ffi.PendingJoin

private const val SHOWN = 2

/**
 * The people asking to join this room, at the top of the conversation. Two cards at most; the rest
 * wait in the members sheet, which the last line opens. A closed card stays hidden for the session.
 */
@Composable
fun JoinRequestCards(session: Session, waiting: List<PendingJoin>, onMore: () -> Unit) {
    if (waiting.isEmpty()) return
    Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        waiting.take(SHOWN).forEach { request ->
            val dismiss = { session.dismissJoin(request.requestId) }
            if (Buccanet.terminal) TerminalJoinLine(session, request, dismiss) else JoinCard(session, request, dismiss)
        }
        if (waiting.size > SHOWN) {
            TextButton(onClick = onMore) { Text("${waiting.size - SHOWN} more waiting to join") }
        }
    }
}

@Composable
private fun JoinCard(session: Session, request: PendingJoin, onDismiss: () -> Unit) {
    val decision = rememberJoinDecision(session, request)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        color = Buccanet.accents.joinCard,
        shape = MaterialTheme.shapes.large,
        shadowElevation = 3.dp,
        modifier = Modifier.fillMaxWidth().testTag("join-request"),
    ) {
        // The answers take the card's whole width, so Let them in stays on one line.
        Column(Modifier.padding(start = 14.dp, top = 14.dp, end = 2.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Avatar(request.face(), 44.dp)
                Column(Modifier.weight(1f).padding(top = 2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("${request.name} would like to join", style = MaterialTheme.typography.titleMedium)
                    Text(WAITING_FOR_ADMIN, style = MaterialTheme.typography.bodyMedium, color = muted)
                }
                DismissJoin(onDismiss, Modifier.offset(y = (-10).dp))
            }
            JoinAnswers(decision, Modifier.align(Alignment.End).padding(end = 12.dp))
            decision.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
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
        Column(Modifier.padding(start = 12.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(painterResource(R.drawable.ic_person_add), null, Modifier.size(20.dp), tint = colors.primary)
                Column(Modifier.weight(1f).padding(top = 12.dp)) {
                    Text(
                        buildAnnotatedString {
                            withStyle(SpanStyle(color = colors.primary, fontWeight = FontWeight.Bold)) { append(handle(request.name)) }
                            append(" wants to join")
                        },
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(WAITING_FOR_ADMIN, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
                DismissJoin(onDismiss, Modifier.align(Alignment.Top))
            }
            JoinAnswers(decision, Modifier.padding(start = 30.dp))
            decision.error?.let { Text(it, color = colors.error, style = MaterialTheme.typography.bodySmall) }
        }
    }
}
