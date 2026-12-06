package chat.buccanet.android.ui.report

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import chat.buccanet.android.Session
import chat.buccanet.android.ui.conversation.SheetInsets
import chat.buccanet.android.ui.conversation.SheetTitle
import chat.buccanet.android.ui.theme.ActionButton
import chat.buccanet.android.ui.theme.SectionTitle
import chat.buccanet.android.ui.theme.commandLabel
import kotlinx.coroutines.launch
import uniffi.buccanet_ffi.ReportReason

/** The form's state: the reason picked, the person's own words, and whether to block as well. */
private class ReportDraft(blockable: Boolean) {
    var reason by mutableStateOf<ReportReason?>(null)
    var details by mutableStateOf("")
    var alsoBlock by mutableStateOf(blockable)
    var busy by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
}

/**
 * Reports a person, or the author of one message, to the Buccanet maintainers: a reason, optional details, and Also
 * block, on by default when this phone knows the person. The sheet closes once the report is sent, and the notice
 * confirms it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportSheet(session: Session, target: ReportTarget, onDismiss: () -> Unit) {
    val draft = remember(target) { ReportDraft(blockable = target.personId != null) }
    val scope = rememberCoroutineScope()
    fun send() {
        val reason = draft.reason ?: return
        draft.busy = true
        scope.launch {
            draft.error = session.sendReport(target, ReportForm(reason, draft.details, draft.alsoBlock))
            draft.busy = false
            if (draft.error == null) onDismiss()
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentWindowInsets = { SheetInsets },
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            SheetTitle(if (target.messageSeq != null) "Report message" else "Report ${target.name}")
            ReportIntro(target)
            ReasonPicker(draft)
            ReportFields(target, draft)
            ActionButton(
                onClick = ::send,
                enabled = draft.reason != null,
                busy = draft.busy,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag("send-report"),
            ) { Text(commandLabel("Send report")) }
        }
    }
}

/** What the report carries and who reads it. */
@Composable
private fun ReportIntro(target: ReportTarget) {
    val quoted = if (target.messageSeq != null) ", your words and this message" else " and your words"
    Text(
        "The Buccanet maintainers receive the reason$quoted. ${target.name} is not told who reported them.",
        Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** The reasons as one group of radio rows, the same picker Appearance uses. */
@Composable
private fun ReasonPicker(draft: ReportDraft) {
    SectionTitle("Reason")
    Column(Modifier.selectableGroup().padding(horizontal = 8.dp)) {
        ReportReasons.forEach { (reason, label) ->
            Row(
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
                    .selectable(selected = draft.reason == reason, role = Role.RadioButton) { draft.reason = reason }
                    .padding(horizontal = 8.dp, vertical = 10.dp).testTag("report-reason-${reason.name.lowercase()}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                RadioButton(selected = draft.reason == reason, onClick = null)
                Text(label, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

/** The details field, Also block when this phone knows the person, and the failure of the last try. */
@Composable
private fun ReportFields(target: ReportTarget, draft: ReportDraft) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            draft.details, { draft.details = it },
            Modifier.fillMaxWidth().testTag("report-details"),
            label = { Text("Details (optional)") },
            minLines = 2,
        )
        if (target.personId != null) {
            Row(
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
                    .toggleable(draft.alsoBlock, role = Role.Switch) { draft.alsoBlock = it }
                    .padding(vertical = 8.dp).testTag("report-block"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Also block ${target.name}", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Switch(checked = draft.alsoBlock, onCheckedChange = null)
            }
        }
        draft.error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }
}
