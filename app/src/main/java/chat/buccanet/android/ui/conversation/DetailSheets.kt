package chat.buccanet.android.ui.conversation

import java.time.ZonedDateTime
import java.time.ZoneId
import chat.buccanet.android.ui.rememberToday
import chat.buccanet.android.ui.rememberDateWords
import chat.buccanet.android.ui.momentTime
import chat.buccanet.android.ui.localTime
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.ui.theme.SectionTitle
import chat.buccanet.android.ui.theme.Spacing
import uniffi.buccanet_ffi.ChatMessage
import uniffi.buccanet_ffi.ReactionDetail
import uniffi.buccanet_ffi.Receipt

/** The newest copy of a message the timeline holds, so a sheet follows its changes while it is open. */
@Composable
private fun live(session: Session, message: ChatMessage): ChatMessage {
    val timeline by session.conversations.timeline.collectAsState()
    return timeline?.items?.firstOrNull { it.id == message.id } ?: message
}

/**
 * Who reacted to a message and with what, with a filter per emoji. The rows follow new reactions while the sheet is
 * open; the chosen filter and the scroll position stay, and a filter whose emoji went falls back to All.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReactionsSheet(session: Session, message: ChatMessage, onDismiss: () -> Unit) {
    val current = live(session, message)
    var details by remember { mutableStateOf(emptyList<ReactionDetail>()) }
    LaunchedEffect(current.reactions) { details = session.changes.reactions(current) }
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    val emojis = current.reactions.map { it.emoji }
    val chosen = filter?.takeIf { it in emojis }
    ModalBottomSheet(onDismissRequest = onDismiss, contentWindowInsets = { SheetInsets }) {
        SheetTitle(stringResource(R.string.reactions_title))
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = Spacing.L, vertical = Spacing.S),
            horizontalArrangement = Arrangement.spacedBy(Spacing.S),
        ) {
            val total = current.reactions.sumOf { it.count.toInt() }
            FilterChip(chosen == null, { filter = null }, { Text(stringResource(R.string.reactions_all, total)) })
            current.reactions.forEach { reaction ->
                FilterChip(
                    chosen == reaction.emoji,
                    { filter = reaction.emoji },
                    { Text("${reaction.emoji} ${reaction.count}") },
                    Modifier.testTag("reactions-filter-${reaction.emoji}"),
                )
            }
        }
        val rows = details.filter { chosen == null || it.emoji == chosen }
        LazyColumn(
            Modifier.fillMaxWidth().testTag("reactions-list"),
            contentPadding = PaddingValues(bottom = Spacing.XL),
        ) {
            items(rows, key = { it.deviceId }) { detail ->
                ReactionRow(detail, onRemove = { session.launch { session.changes.react(current, detail.emoji) } })
            }
        }
    }
}

@Composable
private fun ReactionRow(detail: ReactionDetail, onRemove: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Spacing.L, vertical = Spacing.M),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.M),
    ) {
        Text(detail.emoji, style = MaterialTheme.typography.headlineSmall)
        ReactorName(detail, Modifier.weight(1f))
        if (detail.own) {
            TextButton(onClick = onRemove, modifier = Modifier.testTag("reaction-remove")) {
                Text(stringResource(R.string.reactions_remove))
            }
        }
    }
}

@Composable
private fun ReactorName(detail: ReactionDetail, modifier: Modifier) {
    val name = if (detail.own) stringResource(R.string.members_name_you, detail.name) else detail.name
    Text(name, modifier, style = MaterialTheme.typography.bodyLarge)
}

/**
 * How far each other member got with a message of the person: when it was sent, then who read it, who has it and who
 * is still waiting, each with the time this device learned it. The sheet reads the receipts again as a member's read
 * position or the message's ticks move.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InfoSheet(session: Session, message: ChatMessage, onDismiss: () -> Unit) {
    val current = live(session, message)
    var receipts by remember { mutableStateOf(emptyList<Receipt>()) }
    val deliveries by session.conversations.deliveries.collectAsState()
    val state by session.state.collectAsState()
    // Each member's read position arrives with its activity; the ticks move once every member got there.
    val positions = state.activity[current.roomId].orEmpty().map { it.deviceId to it.readSeq }
    LaunchedEffect(current.delivery, deliveries, positions) { receipts = session.changes.receipts(current) }
    val groups = listOf(
        R.string.info_read to receipts.filter { it.read },
        R.string.info_delivered to receipts.filter { it.received && !it.read },
        R.string.info_waiting to receipts.filter { !it.received },
    ).filter { it.second.isNotEmpty() }
    ModalBottomSheet(onDismissRequest = onDismiss, contentWindowInsets = { SheetInsets }) {
        SheetTitle(stringResource(R.string.info_title))
        Text(
            current.text,
            Modifier.padding(horizontal = Spacing.L, vertical = Spacing.S),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 3,
        )
        val zone = remember { ZoneId.systemDefault() }
        val moment = moments(zone)
        LazyColumn(Modifier.fillMaxWidth().testTag("info-list"), contentPadding = PaddingValues(bottom = Spacing.XL)) {
            item(key = "sent") {
                SectionTitle(stringResource(R.string.info_sent))
                InfoRow(moment(localTime(current.at, zone)), null)
            }
            groups.forEach { (title, members) ->
                item(key = "title-$title") { SectionTitle(stringResource(title)) }
                items(members, key = { "$title-${it.deviceId}" }) { receipt ->
                    val at = if (receipt.read) receipt.readAtMs else receipt.receivedAtMs
                    InfoRow(receipt.name, at?.let { moment(localTime(it.toLong(), zone)) })
                }
            }
        }
    }
}

/** Turns a moment into the words of a detail screen, today's clock or the day and the clock. */
@Composable
private fun moments(zone: ZoneId): (ZonedDateTime) -> String {
    val words = rememberDateWords()
    val today = rememberToday(zone)
    return { momentTime(it, today, words) }
}

/** A line of the message info: a member, or the sending, with the time when this device knows it. */
@Composable
private fun InfoRow(label: String, time: String?) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Spacing.L, vertical = Spacing.S),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        time?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
