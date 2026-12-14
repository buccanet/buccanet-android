package chat.buccanet.android.ui.conversation

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import chat.buccanet.android.Session
import chat.buccanet.android.ui.report.ReportTarget
import chat.buccanet.android.ui.report.reportTarget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import uniffi.buccanet_ffi.AttachmentKind
import uniffi.buccanet_ffi.AttachmentView
import uniffi.buccanet_ffi.ChatMessage
import uniffi.buccanet_ffi.MessageActions
import uniffi.buccanet_ffi.RoomInfo
import uniffi.buccanet_ffi.RsvpAnswer

/** The sheets and dialogs a message's actions open, one at a time. */
sealed interface MessageSheet {
    class Emoji(val message: ChatMessage) : MessageSheet
    class Reactions(val message: ChatMessage) : MessageSheet
    class Info(val message: ChatMessage) : MessageSheet

    /** Messages to forward; [needsDownload] holds the send until this device has their attachments. */
    class Forward(val messages: List<ChatMessage>, val needsDownload: Boolean) : MessageSheet
    class Pin(val message: ChatMessage) : MessageSheet
    class Delete(val messages: List<ChatMessage>, val forEveryone: Boolean) : MessageSheet
    class SelectText(val text: String) : MessageSheet
    class Member(val deviceId: String) : MessageSheet
    class PollVoters(val message: ChatMessage) : MessageSheet
    class EditEvent(val message: ChatMessage) : MessageSheet
    class EditPoll(val message: ChatMessage) : MessageSheet
}

/**
 * What the person is doing with the messages of one room: the message whose actions are open, the messages selected,
 * and the sheet an action opened. Every gesture of a message lands here.
 */
@Stable
class MessageInteraction(
    private val session: Session,
    private val room: () -> RoomInfo,
    private val composition: Composition,
    private val scope: CoroutineScope,
    private val effects: InteractionEffects,
) : MessageHandlers {
    private val changes get() = session.changes

    var context by mutableStateOf<ContextTarget?>(null)
        private set
    var sheet by mutableStateOf<MessageSheet?>(null)

    /** The selected messages by id, each with what the core allows on it. */
    var selected by mutableStateOf<Map<String, Selected>>(emptyMap())
        private set

    val selecting: Boolean get() = selected.isNotEmpty()

    override fun onPress(message: ChatMessage, bounds: Rect) {
        if (selecting) {
            toggle(message)
            return
        }
        scope.launch { context = ContextTarget(message, bounds, changes.actions(message)) }
    }

    override fun onDoubleTap(message: ChatMessage) {
        if (message.seq == 0UL || message.deleted) return
        scope.launch { changes.react(message, QuickReactions.first()) }
    }

    override fun onSwipeReply(message: ChatMessage) = composition.startReply(message)

    override fun onTap(message: ChatMessage): Boolean {
        if (!selecting) return false
        toggle(message)
        return true
    }

    override fun isSelected(message: ChatMessage) = message.id in selected

    override fun onRetry(message: ChatMessage) {
        scope.launch { session.conversations.retry(message) }
    }

    override fun onDiscard(message: ChatMessage) {
        scope.launch { session.conversations.discard(message) }
    }

    override fun onQuote(message: ChatMessage) {
        val quote = message.replyTo ?: return
        // A private reply's quote leads back to its message in the room it came from.
        quote.origin?.let { origin ->
            session.show(origin.roomId, quote.id)
            return
        }
        scope.launch {
            // The jump reads the message from the phone, so it lands only on a message this device holds.
            val found = !quote.deleted && session.conversations.jumpTo(message.roomId, quote.id)
            if (!found) effects.notFound()
        }
    }

    override fun onReactions(message: ChatMessage) {
        sheet = MessageSheet.Reactions(message)
    }

    override fun onMention(deviceId: String) {
        sheet = MessageSheet.Member(deviceId)
    }

    /** A photo or a video opens the viewer over the room's pictures; a document opens in the app that reads it. */
    override fun onMedia(message: ChatMessage, attachment: AttachmentView) {
        if (selecting) {
            toggle(message)
            return
        }
        val visual = attachment.kind == AttachmentKind.IMAGE || attachment.kind == AttachmentKind.VIDEO
        if (visual) viewing = message to attachment else scope.launch { effects.openFile(attachment) }
    }

    override fun onCancel(message: ChatMessage, attachment: AttachmentView) {
        scope.launch { session.media.cancel(message.roomId, attachment.id) }
    }

    override fun onResume(message: ChatMessage, attachment: AttachmentView) {
        scope.launch { session.media.resume(message.roomId, attachment.id) }
    }

    override fun onVote(message: ChatMessage, choices: List<Int>) {
        scope.launch { session.gatherings.vote(message, choices) }
    }

    override fun onPollDetails(message: ChatMessage) {
        sheet = MessageSheet.PollVoters(message)
    }

    override fun onClosePoll(message: ChatMessage) {
        scope.launch { session.gatherings.closePoll(message) }
    }

    override fun onRsvp(message: ChatMessage, answer: RsvpAnswer) {
        scope.launch { session.gatherings.rsvp(message, answer) }
    }

    override fun onEditEvent(message: ChatMessage) {
        sheet = MessageSheet.EditEvent(message)
    }

    override fun onCancelEvent(message: ChatMessage) {
        val info = message.event?.info ?: return
        scope.launch { session.gatherings.updateEvent(message, info.copy(cancelled = true)) }
    }

    override fun onAddShared(message: ChatMessage) {
        scope.launch { session.people.addShared(message.roomId, message.id) }
    }

    override fun onMessagePerson(personId: String) {
        scope.launch {
            runCatching { session.people.openDirect(personId) }
                .onSuccess { room -> room?.let { session.show(it.roomId) } }
                .onFailure(session::fail)
        }
    }

    /** The picture the viewer opens on. */
    var viewing by mutableStateOf<Pair<ChatMessage, AttachmentView>?>(null)

    fun closeContext() {
        context = null
    }

    /** The person picked an emoji in the bar or the full picker. */
    fun react(message: ChatMessage, emoji: String) {
        context = null
        sheet = null
        scope.launch { changes.react(message, emoji) }
    }

    /** Runs one action of the open menu on its message. */
    fun act(action: MessageAction) {
        val target = context ?: return
        context = null
        val message = target.message
        when (action) {
            MessageAction.REPLY -> composition.startReply(message)

            MessageAction.REPLY_PRIVATELY -> scope.launch {
                val chat = session.changes.openPrivateReply(message) ?: return@launch
                session.refreshRooms()
                session.show(chat.roomId)
            }

            MessageAction.COPY -> effects.copy(message.text)

            MessageAction.FORWARD ->
                sheet = MessageSheet.Forward(listOf(message), target.actions?.forwardNeedsDownload == true)

            MessageAction.STAR, MessageAction.UNSTAR -> scope.launch { changes.star(message, !message.starred) }

            MessageAction.PIN -> sheet = MessageSheet.Pin(message)

            MessageAction.UNPIN -> scope.launch { changes.pin(message, null) }

            MessageAction.EDIT ->
                if (message.poll != null) sheet = MessageSheet.EditPoll(message) else composition.startEdit(message)

            MessageAction.INFO -> sheet = MessageSheet.Info(message)

            MessageAction.SELECT -> selected = mapOf(message.id to Selected(message, target.actions))

            MessageAction.SELECT_TEXT -> sheet = MessageSheet.SelectText(message.text)

            MessageAction.DELETE ->
                sheet =
                    MessageSheet.Delete(listOf(message), target.actions?.deleteForEveryone == true)

            MessageAction.REPORT -> effects.report(message.reportTarget(room().members))
        }
    }

    private fun toggle(message: ChatMessage) {
        if (message.id in selected) {
            selected = selected - message.id
            return
        }
        scope.launch {
            val allowed = changes.actions(message)
            selected = selected + (message.id to Selected(message, allowed))
        }
    }

    fun clearSelection() {
        selected = emptyMap()
    }

    /** The selected messages, oldest first. */
    val selection: List<Selected> get() = selected.values.sortedBy { it.message.seq }

    fun copySelection() {
        effects.copy(
            selection.map { it.message }.filter { it.text.isNotBlank() && !it.deleted }.let(effects::transcript),
        )
        clearSelection()
    }

    fun forwardSelection() {
        val chosen = selection.filter { it.actions.offersForward() }
        sheet = MessageSheet.Forward(chosen.map { it.message }, chosen.any { it.actions?.forwardNeedsDownload == true })
        clearSelection()
    }

    /** Stars every selected message, or takes the stars back when all of them already have one. */
    fun starSelection() {
        val messages = selection.map { it.message }.filterNot { it.deleted }
        val starred = messages.all { it.starred }
        scope.launch { messages.forEach { changes.star(it, !starred) } }
        clearSelection()
    }

    fun deleteSelection() {
        val all = selection
        sheet = MessageSheet.Delete(all.map { it.message }, all.all { it.actions?.deleteForEveryone == true })
        clearSelection()
    }

    /** Deletes for the person alone, with a few seconds to take it back. */
    fun deleteForMe(messages: List<ChatMessage>) {
        sheet = null
        scope.launch {
            val done = messages.filter { changes.deleteForMe(it) }
            if (done.isNotEmpty() && effects.offerUndo(done.size)) done.forEach { changes.undoDeleteForMe(it) }
        }
    }

    fun deleteForEveryone(messages: List<ChatMessage>) {
        sheet = null
        scope.launch { messages.forEach { changes.deleteForEveryone(it) } }
    }
}

/** A selected message and what the core allows on it. */
class Selected(val message: ChatMessage, val actions: MessageActions?)

/** What the interaction asks of the screen: the clipboard, the snackbar, the report sheet. */
interface InteractionEffects {
    fun copy(text: String)
    fun transcript(messages: List<ChatMessage>): String
    fun report(target: ReportTarget)
    fun notFound()

    /** Opens a document the phone holds in the app that reads its type. */
    suspend fun openFile(attachment: AttachmentView)

    /** Shows Undo for a few seconds; true when the person took it. */
    suspend fun offerUndo(count: Int): Boolean
}
