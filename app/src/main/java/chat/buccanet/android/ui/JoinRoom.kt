package chat.buccanet.android.ui

import chat.buccanet.android.INVALID_INPUT
import chat.buccanet.android.NOT_FOUND
import chat.buccanet.android.failureCode
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.failureText
import chat.buccanet.android.ui.theme.ActionButton
import chat.buccanet.android.ui.theme.Spacing
import kotlinx.coroutines.launch
import uniffi.buccanet_ffi.DeviceKind
import uniffi.buccanet_ffi.RoomPreview
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Where joining from a link stands: the link to type, the invite being read, the room it opens, or why it opens none. */
private sealed interface JoinStep {
    data object Typing : JoinStep

    data class Reading(val link: String) : JoinStep

    data class Seen(val link: String, val room: RoomPreview) : JoinStep

    data class Refused(@param:StringRes val reason: Int) : JoinStep
}

/**
 * Joins a room from its invite link. A link the app was opened with is read at once; otherwise the person pastes one
 * first. The preview names the room, counts its members and says whether an admin lets people in, so the person
 * recognises the group before joining it. A room this device is in already offers Open, which [onOpen] takes, in
 * place of Join. An expired or revoked link says so and offers nothing to join.
 */
@Composable
fun JoinDialog(session: Session, initial: String, onOpen: (String) -> Unit, onDismiss: () -> Unit) {
    val first = if (initial.isBlank()) JoinStep.Typing else JoinStep.Reading(initial.trim())
    var step by remember { mutableStateOf(first) }
    val reading = step as? JoinStep.Reading
    LaunchedEffect(reading) {
        val link = reading?.link ?: return@LaunchedEffect
        // The whole link goes to the core: its `#` fragment holds the room's name and the admins' request keys.
        step = runCatching { session.previewInvite(link) }
            .fold({ JoinStep.Seen(link, it) }, { JoinStep.Refused(inviteFailure(it)) })
    }
    when (val current = step) {
        JoinStep.Typing -> LinkStep(onRead = { step = JoinStep.Reading(it) }, onDismiss)
        is JoinStep.Reading -> ReadingStep(onDismiss)
        is JoinStep.Seen -> PreviewStep(session, current, onOpen, onDismiss)
        is JoinStep.Refused -> RefusedStep(current.reason, onDismiss)
    }
}

@Composable
private fun LinkStep(onRead: (String) -> Unit, onDismiss: () -> Unit) {
    var link by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialogs_join_room)) },
        text = {
            OutlinedTextField(
                link,
                { link = it },
                label = { Text(stringResource(R.string.dialogs_invite_link)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("invite-link"),
            )
        },
        confirmButton = {
            ActionButton(onClick = { onRead(link.trim()) }, enabled = link.isNotBlank()) {
                Text(stringResource(R.string.dialogs_continue))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}

@Composable
private fun ReadingStep(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { CircularProgressIndicator(Modifier.testTag("invite-reading")) },
        title = { Text(stringResource(R.string.dialogs_preview_reading)) },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}

/**
 * The room a link opens, with Join and Cancel; Join asks to join and closes once the relay took the request. A room
 * this device is in already says so, with Open.
 */
@Composable
private fun PreviewStep(session: Session, seen: JoinStep.Seen, onOpen: (String) -> Unit, onDismiss: () -> Unit) {
    val room = seen.room
    // A room this device is in has its own name, which a link made before rooms carried names lacks.
    val held by session.state.collectAsState()
    val known = held.rooms.firstOrNull { it.roomId == room.roomId }?.displayName()
    val title = room.title ?: known ?: stringResource(R.string.rooms_untitled)
    val joining = remember { Joining() }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = { if (!joining.busy) onDismiss() },
        icon = { Avatar(Face(title, DeviceKind.HUMAN, room.roomId), 64.dp) },
        title = { Text(title, Modifier.testTag("invite-room")) },
        text = { PreviewFacts(room, joining.error) },
        confirmButton = {
            if (room.joined) {
                ActionButton(onClick = { onOpen(room.roomId) }, modifier = Modifier.testTag("invite-open")) {
                    Text(stringResource(R.string.dialogs_open))
                }
            } else {
                ActionButton(
                    onClick = { scope.launch { joining.join(session, seen.link, onJoined = onDismiss) } },
                    busy = joining.busy,
                    modifier = Modifier.testTag("ask-join"),
                ) { Text(stringResource(R.string.dialogs_join)) }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}

/** A join on its way: busy while the relay takes the request, and why it was refused when it was. */
@Stable
private class Joining {
    var busy by mutableStateOf(false)
        private set

    @get:StringRes
    var error by mutableStateOf<Int?>(null)
        private set

    suspend fun join(session: Session, link: String, onJoined: () -> Unit) {
        busy = true
        runCatching { session.join(link) }
            .onSuccess { onJoined() }
            .onFailure {
                error = failureText(it)
                busy = false
            }
    }
}

@Composable
private fun PreviewFacts(room: RoomPreview, @StringRes error: Int?) {
    val faint = MaterialTheme.colorScheme.onSurfaceVariant
    val centred = MaterialTheme.typography.bodyMedium.copy(textAlign = TextAlign.Center)
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(Spacing.S), Alignment.CenterHorizontally) {
        val members = room.memberCount.toInt()
        Text(pluralStringResource(R.plurals.rooms_members, members, members), Modifier.testTag("invite-members"))
        if (room.joined) {
            Text(stringResource(R.string.dialogs_preview_joined), Modifier.testTag("invite-joined"), style = centred)
        } else {
            Text(stringResource(R.string.dialogs_preview_lead), style = centred)
            val access = if (room.approval) R.string.dialogs_preview_approval else R.string.dialogs_preview_open
            Text(stringResource(access), style = centred)
        }
        val until = stringResource(R.string.dialogs_preview_until, inviteDay(room.expiresAt))
        Text(until, style = MaterialTheme.typography.bodySmall.copy(textAlign = TextAlign.Center), color = faint)
        error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
    }
}

/**
 * Why a link opens no room: a link that is no invite, or an invite the relay does not know, says so in the join's
 * words; any other failure keeps the words every failure has.
 */
@StringRes
private fun inviteFailure(error: Throwable): Int = when (error.failureCode()) {
    NOT_FOUND, INVALID_INPUT -> R.string.failure_invite_unknown
    else -> failureText(error)
}

/** The day an invite stops working, in the phone's words, from the relay's RFC 3339 time. */
fun inviteDay(expiresAt: String): String = OffsetDateTime.parse(expiresAt)
    .atZoneSameInstant(ZoneId.systemDefault())
    .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG))

@Composable
private fun RefusedStep(@StringRes reason: Int, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialogs_preview_unavailable)) },
        text = { Text(stringResource(reason), Modifier.testTag("invite-refused")) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_close)) } },
    )
}
