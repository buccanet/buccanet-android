package chat.buccanet.android.ui.conversation

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.ui.contacts.BlockDialog
import uniffi.buccanet_ffi.MemberInfo

/** Whether a member's person is blocked, and how to change it. */
class BlockActions(val blocked: Boolean, val onBlock: () -> Unit, val onUnblock: () -> Unit)

/** What an admin does to another member of a group: make it admin or dismiss it as admin, and remove it. */
class AdminActions(val onRole: (Boolean) -> Unit, val onRemove: () -> Unit)

/**
 * What a member's more button offers: blocking when its person is known, silencing, reporting, and for an admin of a
 * group, the member's role and removing it.
 */
class MenuActions(
    val block: BlockActions?,
    val onSilence: (Boolean) -> Unit,
    val onReport: () -> Unit,
    val admin: AdminActions?,
)

/**
 * An admin's actions on [member], or null when this person is no admin of a group. They run in the session, since
 * the member's row moves or leaves the sheet as the change lands and would cancel them.
 */
fun Session.adminActions(roomId: String, member: MemberInfo?): AdminActions? {
    val deviceId = member?.deviceId ?: return null
    return AdminActions(
        onRole = { admin -> launch { gatherings.setAdmin(roomId, deviceId, admin) } },
        onRemove = { launch { gatherings.removeMember(roomId, deviceId) } },
    )
}

/** A menu action that asks first, with the words of its dialog. */
private enum class Confirm(
    @param:StringRes val title: Int,
    @param:StringRes val body: Int,
    @param:StringRes val yes: Int,
    val tag: String,
) {
    MAKE_ADMIN(
        R.string.members_make_admin_title,
        R.string.members_make_admin_body,
        R.string.members_make_admin,
        "make-admin",
    ),
    DISMISS_ADMIN(
        R.string.members_dismiss_admin_title,
        R.string.members_dismiss_admin_body,
        R.string.members_dismiss,
        "dismiss-admin",
    ),
    REMOVE(R.string.members_remove_title, R.string.members_remove_body, R.string.members_remove_confirm, "remove"),
}

/**
 * Report, Silence or Hear notifications, Block, and for an admin of a group Make admin or Dismiss as admin and
 * Remove from room, behind a member's more button. Block, the role and Remove each ask first, saying what they do.
 */
@Composable
fun MemberMenu(member: MemberInfo, actions: MenuActions) {
    var open by remember { mutableStateOf(false) }
    var blocking by remember { mutableStateOf(false) }
    var asking by remember { mutableStateOf<Confirm?>(null) }
    val close = { action: () -> Unit ->
        {
            open = false
            action()
        }
    }
    Box {
        IconButton(onClick = { open = true }, modifier = Modifier.testTag("member-more")) {
            Icon(painterResource(R.drawable.ic_more), stringResource(R.string.members_more_for, member.name))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            MenuItem(R.string.members_report, "member-report", close(actions.onReport))
            val silence = !member.silenced
            val words = if (silence) R.string.members_silence_notifications else R.string.members_hear_notifications
            MenuItem(words, if (silence) "member-silence" else "member-unsilence", close { actions.onSilence(silence) })
            actions.block?.let { block ->
                if (block.blocked) {
                    MenuItem(R.string.common_unblock, "member-unblock", close(block.onUnblock))
                } else {
                    MenuItem(R.string.common_block, "member-block", close { blocking = true })
                }
            }
            if (actions.admin != null) AdminItems(member) { confirm -> close { asking = confirm }() }
        }
    }
    MemberDialogs(member, actions, Asking(blocking, asking), onDone = {
        blocking = false
        asking = null
    })
}

/** The role and the removal, for an admin of a group. */
@Composable
private fun AdminItems(member: MemberInfo, onAsk: (Confirm) -> Unit) {
    if (member.admin) {
        MenuItem(R.string.members_dismiss_admin, "member-dismiss-admin") { onAsk(Confirm.DISMISS_ADMIN) }
    } else {
        MenuItem(R.string.members_make_admin, "member-make-admin") { onAsk(Confirm.MAKE_ADMIN) }
    }
    MenuItem(R.string.members_remove, "member-remove") { onAsk(Confirm.REMOVE) }
}

/** Which dialog a member's menu has open. */
private class Asking(val blocking: Boolean, val confirm: Confirm?)

@Composable
private fun MemberDialogs(member: MemberInfo, actions: MenuActions, asking: Asking, onDone: () -> Unit) {
    val block = actions.block
    if (asking.blocking && block != null) {
        BlockDialog(member.name, onDismiss = onDone, onBlock = {
            onDone()
            block.onBlock()
        })
    }
    val confirm = asking.confirm ?: return
    val admin = actions.admin ?: return
    ConfirmDialog(confirm, member.name, onDismiss = onDone) {
        onDone()
        when (confirm) {
            Confirm.MAKE_ADMIN -> admin.onRole(true)
            Confirm.DISMISS_ADMIN -> admin.onRole(false)
            Confirm.REMOVE -> admin.onRemove()
        }
    }
}

/**
 * An admin's buttons on a member's profile: Make room admin or Dismiss as admin, then Remove from room, each asking
 * first and saying what it does, as the member's menu does.
 */
@Composable
fun AdminButtons(member: MemberInfo, admin: AdminActions) {
    var asking by remember { mutableStateOf<Confirm?>(null) }
    val role = if (member.admin) Confirm.DISMISS_ADMIN else Confirm.MAKE_ADMIN
    TextButton(onClick = { asking = role }, modifier = Modifier.testTag("profile-${role.tag}")) {
        Text(stringResource(if (member.admin) R.string.members_dismiss_admin else R.string.members_make_admin))
    }
    TextButton(onClick = { asking = Confirm.REMOVE }, modifier = Modifier.testTag("profile-remove")) {
        Text(stringResource(R.string.members_remove), color = MaterialTheme.colorScheme.error)
    }
    val confirm = asking ?: return
    ConfirmDialog(confirm, member.name, onDismiss = { asking = null }) {
        asking = null
        when (confirm) {
            Confirm.MAKE_ADMIN -> admin.onRole(true)
            Confirm.DISMISS_ADMIN -> admin.onRole(false)
            Confirm.REMOVE -> admin.onRemove()
        }
    }
}

/** Asks an admin to confirm a change to a member, saying what it does. */
@Composable
private fun ConfirmDialog(confirm: Confirm, name: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val danger = confirm != Confirm.MAKE_ADMIN
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(confirm.title, name)) },
        text = { Text(stringResource(confirm.body, name)) },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.testTag("member-confirm")) {
                Text(
                    stringResource(confirm.yes),
                    color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}

@Composable
private fun MenuItem(@StringRes label: Int, tag: String, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(stringResource(label)) }, modifier = Modifier.testTag(tag), onClick = onClick)
}
