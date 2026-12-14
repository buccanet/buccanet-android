package chat.buccanet.android.ui.report

import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.ui.conversation.SheetInsets
import chat.buccanet.android.ui.conversation.SheetTitle
import chat.buccanet.android.ui.theme.ActionButton
import chat.buccanet.android.ui.theme.SectionTitle
import chat.buccanet.android.ui.theme.Spacing
import chat.buccanet.android.ui.theme.commandLabel
import kotlinx.coroutines.launch
import uniffi.buccanet_ffi.ReportReason

/** The form's state: the reason picked, the person's own words, whether to block as well, and the last failure. */
private class ReportDraft(blockable: Boolean) {
    var reason by mutableStateOf<ReportReason?>(null)
    var details by mutableStateOf("")
    var alsoBlock by mutableStateOf(blockable)
    var busy by mutableStateOf(false)
    var error by mutableStateOf<Int?>(null)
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
    val resources = LocalResources.current
    fun send() {
        val reason = draft.reason ?: return
        draft.busy = true
        scope.launch {
            draft.error = session.sendReport(target, ReportForm(reason, draft.details, draft.alsoBlock), resources)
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
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = Spacing.XL)) {
            SheetTitle(
                if (target.messageSeq != null) {
                    stringResource(R.string.report_message_title)
                } else {
                    stringResource(R.string.report_person_title, target.name)
                },
            )
            ReportIntro(target)
            ReasonPicker(draft)
            ReportFields(target, draft)
            ActionButton(
                onClick = ::send,
                enabled = draft.reason != null,
                busy = draft.busy,
                modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.L).testTag("send-report"),
            ) { Text(commandLabel(stringResource(R.string.report_send))) }
        }
    }
}

/** Says what the report carries and who reads it. */
@Composable
private fun ReportIntro(target: ReportTarget) {
    val intro = if (target.messageSeq != null) R.string.report_intro_message else R.string.report_intro
    Text(
        stringResource(intro, target.name),
        Modifier.padding(start = Spacing.L, end = Spacing.L, top = Spacing.S),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Lists the reasons as one group of radio rows, the same picker Appearance uses. */
@Composable
private fun ReasonPicker(draft: ReportDraft) {
    SectionTitle(stringResource(R.string.report_reason_title))
    Column(Modifier.selectableGroup().padding(horizontal = Spacing.S)) {
        ReportReasons.forEach { (reason, label) ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = Spacing.TouchTarget).clip(MaterialTheme.shapes.small)
                    .selectable(selected = draft.reason == reason, role = Role.RadioButton) { draft.reason = reason }
                    .padding(horizontal = Spacing.S, vertical = Spacing.M)
                    .testTag("report-reason-${reason.name.lowercase()}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.M),
            ) {
                RadioButton(selected = draft.reason == reason, onClick = null)
                Text(stringResource(label), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

/** Shows the details field, Also block when this phone knows the person, and the failure of the last try. */
@Composable
private fun ReportFields(target: ReportTarget, draft: ReportDraft) {
    Column(Modifier.padding(Spacing.L), verticalArrangement = Arrangement.spacedBy(Spacing.M)) {
        OutlinedTextField(
            draft.details,
            { draft.details = it },
            Modifier.fillMaxWidth().testTag("report-details"),
            label = { Text(stringResource(R.string.report_details_label)) },
            minLines = 2,
        )
        if (target.personId != null) {
            Row(
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
                    .toggleable(draft.alsoBlock, role = Role.Switch) { draft.alsoBlock = it }
                    .padding(vertical = Spacing.S).testTag("report-block"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.report_also_block, target.name),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Switch(checked = draft.alsoBlock, onCheckedChange = null)
            }
        }
        draft.error?.let {
            Text(
                stringResource(it),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
