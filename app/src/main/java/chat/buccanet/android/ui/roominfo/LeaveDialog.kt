package chat.buccanet.android.ui.roominfo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import chat.buccanet.android.R
import chat.buccanet.android.ui.theme.Spacing
import uniffi.buccanet_ffi.MemberInfo
import uniffi.buccanet_ffi.RoomInfo

/** True for a group this device is the only member of: leaving it closes the room for good. */
fun RoomInfo.leavingCloses(): Boolean = peer == null && !devices && members.size <= 1

/**
 * The members who may take the admin role from this person before they leave: in a group whose only admin is this
 * person and which others stay in, every other member; elsewhere, nobody, since leaving needs no successor.
 */
fun RoomInfo.successors(): List<MemberInfo> {
    if (peer != null || devices || !admin) return emptyList()
    val others = members.filterNot { it.own }
    val otherAdmins = others.any { it.admin }
    return if (otherAdmins) emptyList() else others
}

/**
 * What leaving a room does, said before it happens: no more messages, and its history goes from this phone. A group
 * the person is alone in is deleted, and the dialog says so. The only admin of a group others stay in first names
 * who takes the role, and [onLeave] receives that member.
 */
@Composable
fun LeaveDialog(room: RoomInfo, name: String, onLeave: (MemberInfo?) -> Unit, onDismiss: () -> Unit) {
    val successors = room.successors()
    if (successors.isNotEmpty()) {
        SuccessorDialog(name, successors, onLeave = { onLeave(it) }, onDismiss = onDismiss)
        return
    }
    val body = if (room.leavingCloses()) R.string.leave_alone_body else R.string.leave_body
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.leave_title, name)) },
        text = { Text(stringResource(body)) },
        confirmButton = {
            TextButton(onClick = { onLeave(null) }, modifier = Modifier.testTag("leave-confirm")) {
                Text(stringResource(R.string.leave_confirm), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}

/** Asks the only admin to choose who takes the role, then makes them admin and leaves. */
@Composable
private fun SuccessorDialog(
    name: String,
    members: List<MemberInfo>,
    onLeave: (MemberInfo) -> Unit,
    onDismiss: () -> Unit,
) {
    var chosen by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.leave_successor_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.leave_successor_body, name))
                members.forEach { member ->
                    SuccessorRow(member, member.deviceId == chosen) { chosen = member.deviceId }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { members.firstOrNull { it.deviceId == chosen }?.let(onLeave) },
                enabled = chosen != null,
                modifier = Modifier.testTag("leave-successor-confirm"),
            ) { Text(stringResource(R.string.leave_successor_confirm), color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}

@Composable
private fun SuccessorRow(member: MemberInfo, selected: Boolean, onPick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = Spacing.TouchTarget)
            .selectable(selected, role = Role.RadioButton, onClick = onPick).testTag("leave-successor"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.S),
    ) {
        RadioButton(selected, onClick = null)
        Text(member.name)
    }
}
