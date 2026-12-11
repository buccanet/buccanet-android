package chat.buccanet.android.ui.conversation

import android.content.ClipData
import android.os.Build
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalResources
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.ui.report.ReportTarget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import uniffi.buccanet_ffi.ChatMessage
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** How long Undo stays after a deletion for the person. */
private const val UNDO_MS = 5_000L

/** The open menu of a message, then the one sheet or dialog an action opened. */
@Composable
fun MessageOverlays(session: Session, interaction: MessageInteraction, onMember: (String) -> Unit) {
    interaction.context?.let { target ->
        val message = target.message
        ContextOverlay(
            target,
            onDismiss = interaction::closeContext,
            bar = {
                if (target.actions?.react == true) {
                    ReactionBar(
                        mine = message.reactions.firstOrNull { it.mine }?.emoji,
                        onReact = { interaction.react(message, it) },
                        onMore = { interaction.closeContext(); interaction.sheet = MessageSheet.Emoji(message) },
                    )
                }
            },
            card = { ActionCard(offered(message, target.actions), interaction::act) },
        )
    }
    val close = { interaction.sheet = null }
    when (val sheet = interaction.sheet) {
        is MessageSheet.Emoji -> EmojiPicker(onPick = { interaction.react(sheet.message, it) }, onDismiss = close)
        is MessageSheet.Reactions -> ReactionsSheet(session, sheet.message, close)
        is MessageSheet.Info -> InfoSheet(session, sheet.message, close)
        is MessageSheet.Forward -> ForwardSheet(session, sheet.messages, close)
        is MessageSheet.Pin -> PinDialog(
            onPin = { length -> close(); session.launch { session.changes.pin(sheet.message, length) } },
            onDismiss = close,
        )
        is MessageSheet.Delete -> DeleteDialog(
            sheet.messages.size,
            sheet.forEveryone,
            onForMe = { interaction.deleteForMe(sheet.messages) },
            onForEveryone = { interaction.deleteForEveryone(sheet.messages) },
            onDismiss = close,
        )
        is MessageSheet.SelectText -> SelectTextDialog(sheet.text, close)
        is MessageSheet.Member -> {
            close()
            onMember(sheet.deviceId)
        }
        null -> Unit
    }
}

/** The screen's side of the interaction: the clipboard, Undo in a snackbar, the report sheet and the notices. */
@Composable
fun rememberEffects(session: Session, undo: SnackbarHostState, onReport: (ReportTarget) -> Unit): InteractionEffects {
    val clipboard = LocalClipboard.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    return remember(session, undo) {
        object : InteractionEffects {
            override fun copy(text: String) = copyText(scope, clipboard, text) { session.notify(R.string.conversation_copied) }

            override fun transcript(messages: List<ChatMessage>) = transcriptOf(messages)

            override fun report(target: ReportTarget) = onReport(target)

            override fun notFound() = session.notify(R.string.message_quote_missing)

            override suspend fun offerUndo(count: Int): Boolean {
                val words = resources.getQuantityString(R.plurals.delete_done, count, count)
                val result = withTimeoutOrNull(UNDO_MS) {
                    undo.showSnackbar(words, resources.getString(R.string.delete_undo), duration = SnackbarDuration.Indefinite)
                }
                if (result == null) undo.currentSnackbarData?.dismiss()
                return result == SnackbarResult.ActionPerformed
            }
        }
    }
}

private fun copyText(scope: CoroutineScope, clipboard: androidx.compose.ui.platform.Clipboard, text: String, onCopied: () -> Unit) {
    scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(null, text))) }
    // Android 13 and later confirm a copy themselves.
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) onCopied()
}

/** Messages as plain text, oldest first: `[date time] Name: text`, each on its own lines. */
fun transcriptOf(messages: List<ChatMessage>, zone: ZoneId = ZoneId.systemDefault()): String {
    val format = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT)
    return messages.sortedBy { it.seq }.joinToString("\n") { message ->
        val at = runCatching { java.time.Instant.parse(message.at).atZone(zone).format(format) }.getOrDefault(message.at)
        "[$at] ${message.authorName}: ${message.text}"
    }
}
