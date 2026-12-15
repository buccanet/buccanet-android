package chat.buccanet.android.ui.roominfo

import androidx.compose.foundation.layout.heightIn
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.ui.conversation.disappearingWords
import chat.buccanet.android.ui.previewText
import chat.buccanet.android.ui.theme.SectionTitle
import chat.buccanet.android.ui.theme.Spacing
import uniffi.buccanet_ffi.RoomInfo
import uniffi.buccanet_ffi.SettingsEdit
import uniffi.buccanet_ffi.SharedKind

/** The disappearing times an admin may choose: off, 24 hours, 7 days, 90 days. */
val DisappearingChoices = listOf(0u, 86_400u, 604_800u, 7_776_000u)

/**
 * The room's settings. Admins change who writes, how long new messages last and whether new members receive the
 * history; every other member reads them as they stand.
 */
@Composable
fun RoomSettingsSection(session: Session, room: RoomInfo) {
    Column(Modifier.fillMaxWidth().padding(bottom = Spacing.XL)) {
        SectionTitle(stringResource(R.string.info_settings))
        if (!room.admin) {
            Text(
                stringResource(R.string.info_settings_admins),
                Modifier.padding(horizontal = Spacing.L),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val settings = RoomSettings(room.adminsOnly, room.disappearingSecs, room.shareHistory)
        SettingsChoices(settings, enabled = room.admin) { edit ->
            session.launch { session.gatherings.settings(room.roomId, edit) }
        }
        ApprovalSwitch(room.policy.approval, enabled = room.admin) { edit ->
            session.launch { session.gatherings.settings(room.roomId, edit) }
        }
    }
}

/**
 * Whether an admin lets each newcomer in. An admin turns it on or off; turning it off lets in everyone who waits.
 * Every other member reads it as it stands.
 */
@Composable
private fun ApprovalSwitch(approval: Boolean, enabled: Boolean, onChange: (SettingsEdit) -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .toggleable(approval, enabled = enabled, role = Role.Switch) { onChange(settingsEdit(approval = it)) }
            .padding(horizontal = Spacing.L, vertical = Spacing.M).testTag("setting-approval"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.M),
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.info_approval))
            Text(
                stringResource(if (approval) R.string.info_approval_on else R.string.info_approval_off),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(approval, onCheckedChange = null, enabled = enabled)
    }
}

/** An edit of a room's settings that carries only what it changes; the core keeps every other setting. */
fun settingsEdit(
    adminsOnly: Boolean? = null,
    disappearingSecs: UInt? = null,
    shareHistory: Boolean? = null,
    approval: Boolean? = null,
) = SettingsEdit(adminsOnly, disappearingSecs, shareHistory, approval, maxMembers = null, agentBurst = null)

/** Who writes in a room, how long its new messages last and whether new members receive its history. */
data class RoomSettings(val adminsOnly: Boolean, val disappearingSecs: UInt, val shareHistory: Boolean)

/**
 * The controls of a room's settings, as they stand; each choice hands over an edit that carries only the setting it
 * changes.
 */
@Composable
fun SettingsChoices(settings: RoomSettings, enabled: Boolean, onChange: (SettingsEdit) -> Unit) {
    Choice(R.string.info_everyone_writes, !settings.adminsOnly, enabled, "setting-everyone") {
        onChange(settingsEdit(adminsOnly = false))
    }
    Choice(R.string.info_admins_write, settings.adminsOnly, enabled, "setting-admins-only") {
        onChange(settingsEdit(adminsOnly = true))
    }
    DisappearingChoicesList(settings.disappearingSecs, enabled, onChange)
    Row(
        Modifier.fillMaxWidth()
            .toggleable(settings.shareHistory, enabled = enabled, role = Role.Switch) {
                onChange(settingsEdit(shareHistory = it))
            }
            .padding(horizontal = Spacing.L, vertical = Spacing.M).testTag("setting-history"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.info_history), Modifier.weight(1f))
        Switch(settings.shareHistory, onCheckedChange = null, enabled = enabled)
    }
}

/** How long new messages last: off, 24 hours, 7 days or 90 days, each choice an edit of that setting alone. */
@Composable
fun DisappearingChoicesList(current: UInt, enabled: Boolean, onChange: (SettingsEdit) -> Unit) {
    Text(
        stringResource(R.string.info_disappearing),
        Modifier.padding(start = Spacing.L, top = Spacing.M),
        style = MaterialTheme.typography.titleSmall,
    )
    DisappearingChoices.forEach { secs ->
        val words = if (secs == 0u) stringResource(R.string.info_disappearing_off) else disappearingWords(secs.toInt())
        ChoiceWords(words, current == secs, enabled, "setting-disappearing-$secs") {
            onChange(settingsEdit(disappearingSecs = secs))
        }
    }
}

@Composable
private fun Choice(@StringRes label: Int, selected: Boolean, enabled: Boolean, tag: String, onPick: () -> Unit) =
    ChoiceWords(stringResource(label), selected, enabled, tag, onPick)

@Composable
private fun ChoiceWords(words: String, selected: Boolean, enabled: Boolean, tag: String, onPick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = Spacing.TouchTarget)
            .selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onPick)
            .padding(horizontal = Spacing.L, vertical = Spacing.XS).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.S),
    ) {
        RadioButton(selected, onClick = null, enabled = enabled)
        Text(words)
    }
}

/** The kinds of things a room's details gather and a search keeps to, with their words. */
val SharedKindWords = listOf(
    SharedKind.MEDIA to R.string.info_shared_media,
    SharedKind.FILES to R.string.info_shared_files,
    SharedKind.VOICE to R.string.info_shared_voice,
    SharedKind.LINKS to R.string.info_shared_links,
    SharedKind.POLLS to R.string.info_shared_polls,
)

/** What was shared in the room, by kind; a tap goes to the message it came in. */
@Composable
fun SharedSection(session: Session, roomId: String, direct: Boolean, onMessage: (String) -> Unit) {
    var kind by rememberSaveable { mutableStateOf(SharedKind.MEDIA) }
    val found by produceState(emptyList<uniffi.buccanet_ffi.ChatMessage>(), kind) {
        value = session.gatherings.shared(roomId, kind)
    }
    Column(Modifier.fillMaxWidth()) {
        SectionTitle(stringResource(if (direct) R.string.chat_shared else R.string.info_shared))
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = Spacing.L),
            horizontalArrangement = Arrangement.spacedBy(Spacing.S),
        ) {
            SharedKindWords.forEach { (tab, words) ->
                FilterChip(
                    kind == tab,
                    { kind = tab },
                    { Text(stringResource(words)) },
                    Modifier.testTag("shared-${tab.name.lowercase()}"),
                )
            }
        }
        if (found.isEmpty()) {
            Text(
                stringResource(R.string.info_shared_none),
                Modifier.padding(Spacing.L),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        found.take(SHARED_SHOWN).forEach { message ->
            Text(
                "${message.authorName}: ${previewText(message)}",
                Modifier.fillMaxWidth().clickable {
                    onMessage(message.id)
                }.padding(horizontal = Spacing.L, vertical = Spacing.S).testTag("shared-item"),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The most shared items the details list; the newest come first. */
private const val SHARED_SHOWN = 30

/** What an admin writes about a room: its name on one line, or its description on a few. */
enum class RoomText(@param:StringRes val heading: Int, val lines: TextFieldLineLimits, val tag: String) {
    NAME(R.string.info_rename, TextFieldLineLimits.SingleLine, "rename"),
    DESCRIPTION(R.string.info_description, TextFieldLineLimits.MultiLine(maxHeightInLines = 6), "description"),
}

/** The room's name or description, which admins write and every member reads. */
@Composable
fun RoomTextDialog(kind: RoomText, current: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    val text = rememberTextFieldState(current)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(kind.heading)) },
        text = {
            OutlinedTextField(
                state = text,
                modifier = Modifier.fillMaxWidth().testTag("${kind.tag}-field"),
                lineLimits = kind.lines,
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(text.text.toString().trim()) },
                enabled = kind != RoomText.NAME || text.text.isNotBlank(),
                modifier = Modifier.testTag("${kind.tag}-save"),
            ) { Text(stringResource(R.string.common_done)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}
