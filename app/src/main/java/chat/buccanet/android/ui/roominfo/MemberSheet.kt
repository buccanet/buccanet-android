package chat.buccanet.android.ui.roominfo

import chat.buccanet.android.ui.theme.states
import chat.buccanet.android.ui.theme.Buccanet
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import chat.buccanet.android.ui.conversation.adminActions
import chat.buccanet.android.ui.conversation.AdminButtons
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.ui.Avatar
import chat.buccanet.android.ui.contacts.BlockDialog
import chat.buccanet.android.ui.contacts.blockPerson
import chat.buccanet.android.ui.conversation.SheetInsets
import chat.buccanet.android.ui.face
import chat.buccanet.android.ui.friends.QrCode
import chat.buccanet.android.ui.friends.qrMatrix
import chat.buccanet.android.ui.friends.scanCode
import chat.buccanet.android.ui.report.ReportSheet
import chat.buccanet.android.ui.report.reportTarget
import chat.buccanet.android.ui.theme.Spacing
import kotlinx.coroutines.launch
import uniffi.buccanet_ffi.MemberInfo

/** The digits of a safety number in groups of five, three groups to a line, as both sides read them aloud. */
fun safetyGroups(number: String): List<String> = number.filter(Char::isDigit).chunked(5)

/**
 * One member's profile, as a tap on the member in a list or on their face or name in the room opens it: who it is
 * and its role, Message and Add contact, an admin's buttons on the member, the rooms shared with them, then the
 * safety number with Mark as verified, and Report and Block apart. A tap on the person's own face opens their own
 * profile instead.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemberSheet(session: Session, roomId: String, member: MemberInfo, onDismiss: () -> Unit) {
    if (member.own) {
        LaunchedEffect(member.deviceId) {
            onDismiss()
            session.showProfile()
        }
        return
    }
    val state by session.state.collectAsState()
    val room = state.rooms.firstOrNull { it.roomId == roomId }
    val admin = session.adminActions(roomId, member.takeIf { room?.admin == true && room.peer == null })
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        contentWindowInsets = { SheetInsets },
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(Spacing.L).testTag("member-sheet"),
            verticalArrangement = Arrangement.spacedBy(Spacing.M),
        ) {
            ProfileTop(member)
            PersonActions(session, member, message = true, onDone = onDismiss)
            if (admin != null) AdminButtons(member, admin)
            member.personId?.let { CommonRooms(session, it, onDone = onDismiss) }
            PersonSafety(session, roomId, member)
        }
    }
}

/** The member's face, name, room admin role and verified mark. */
@Composable
private fun ProfileTop(member: MemberInfo) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.M)) {
        Avatar(member.face(), 72.dp)
        Column(Modifier.weight(1f)) {
            Text(member.name, style = MaterialTheme.typography.titleLarge)
            if (member.admin) {
                Text(stringResource(R.string.members_status_admin), color = MaterialTheme.colorScheme.primary)
            }
        }
        if (member.verified) VerifiedMark()
    }
}

/** The mark of a member whose safety number the person checked. */
@Composable
fun VerifiedMark() {
    val label = stringResource(R.string.safety_verified)
    Icon(painterResource(R.drawable.ic_verified), label, tint = Buccanet.states.success)
}

/**
 * Another person's safety number with its QR code and Mark as verified, then Report and Block apart, each confirmed
 * before it acts. The member sheet of a room and the contact info of a direct chat both show it.
 */
@Composable
fun PersonSafety(session: Session, roomId: String, member: MemberInfo) {
    var reporting by remember { mutableStateOf(false) }
    var blocking by remember { mutableStateOf(false) }
    val resources = LocalResources.current
    SafetyNumber(session, member)
    Apart(member, onReport = { reporting = true }, onBlock = { blocking = true })
    if (reporting) ReportSheet(session, member.reportTarget(roomId), onDismiss = { reporting = false })
    val person = member.personId
    if (blocking && person != null) {
        BlockDialog(member.name, onDismiss = { blocking = false }, onBlock = {
            blocking = false
            session.launch {
                runCatching { session.blockPerson(person, member.name, resources) }.onFailure(session::fail)
            }
        })
    }
}

/** The 60 digits, the QR code of them, a scan of the other side's code, and the verified mark. */
@Composable
private fun SafetyNumber(session: Session, member: MemberInfo) {
    val number by produceState<String?>(null, member.deviceId) {
        value = session.gatherings.safetyNumber(member.deviceId)
    }
    val digits = number ?: return
    var scanned by remember { mutableStateOf<Boolean?>(null) }
    Text(stringResource(R.string.safety_title), style = MaterialTheme.typography.titleMedium)
    Text(
        stringResource(R.string.safety_body, member.name),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    safetyGroups(digits).chunked(3).forEach { line ->
        Text(
            line.joinToString("   "),
            Modifier.fillMaxWidth().testTag("safety-digits"),
            fontFamily = FontFamily.Monospace,
            style = MaterialTheme.typography.titleMedium,
        )
    }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        QrCode(
            remember(digits) { qrMatrix(digits) },
            stringResource(R.string.safety_qr),
            Modifier.size(200.dp).testTag("safety-qr"),
        )
    }
    scanned?.let { ScanResult(it) }
    SafetyButtons(session, member, digits) { scanned = it }
}

/** Whether the code the person scanned matches these digits. */
@Composable
private fun ScanResult(same: Boolean) {
    Text(
        stringResource(if (same) R.string.safety_match else R.string.safety_mismatch),
        color = if (same) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
    )
}

/** Scan the other side's code, and Mark as verified or its undoing. */
@Composable
private fun SafetyButtons(session: Session, member: MemberInfo, digits: String, onScanned: (Boolean?) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.S)) {
        OutlinedButton(
            onClick = {
                scope.launch {
                    onScanned(scanCode(context)?.filter(Char::isDigit)?.let { it == digits.filter(Char::isDigit) })
                }
            },
            modifier = Modifier.testTag("safety-scan"),
        ) {
            Text(stringResource(R.string.safety_scan))
        }
        val words = if (member.verified) R.string.safety_unverify else R.string.safety_verify
        OutlinedButton(
            onClick = { scope.launch { session.gatherings.verify(member.deviceId, !member.verified) } },
            modifier = Modifier.testTag("safety-verify"),
        ) {
            Text(stringResource(words))
        }
    }
}

/** Report and Block, apart from each other: reporting tells the relay's operator, blocking stops the person here. */
@Composable
private fun Apart(member: MemberInfo, onReport: () -> Unit, onBlock: () -> Unit) {
    Text(
        stringResource(R.string.member_report_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    TextButton(onClick = onReport, modifier = Modifier.testTag("member-sheet-report")) {
        Text(stringResource(R.string.members_report), color = MaterialTheme.colorScheme.error)
    }
    if (member.personId == null) return
    Text(
        stringResource(R.string.member_block_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    TextButton(onClick = onBlock, modifier = Modifier.testTag("member-sheet-block")) {
        Text(stringResource(R.string.common_block), color = MaterialTheme.colorScheme.error)
    }
}
