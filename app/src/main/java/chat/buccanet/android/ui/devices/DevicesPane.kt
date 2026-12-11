package chat.buccanet.android.ui.devices

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.ui.theme.ActionButton
import chat.buccanet.android.ui.theme.JetBrainsMono
import chat.buccanet.android.ui.theme.SecondaryButton
import chat.buccanet.android.ui.theme.SectionTitle
import chat.buccanet.android.ui.theme.Spacing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import uniffi.buccanet_ffi.DeviceInfo
import uniffi.buccanet_ffi.PendingJoin

/** The person's devices, those waiting with their code, and linking a new one. */
@Composable
fun DevicesPane(session: Session) {
    val state by session.state.collectAsState()
    var linking by remember { mutableStateOf(false) }
    var joining by remember { mutableStateOf(false) }
    // Letting a device in outlives its card, which leaves as soon as the device joins.
    val scope = rememberCoroutineScope()
    val waiting = state.pending.filter { it.code != null }
    LazyColumn(Modifier.fillMaxWidth()) {
        items(waiting, key = { it.requestId }) { request -> WaitingDevice(session, request, scope) }
        item { SectionTitle(stringResource(R.string.devices_section_title)) }
        items(state.devices, key = { it.deviceId }) { device -> DeviceRow(session, device) }
        item {
            Row(Modifier.padding(Spacing.L), horizontalArrangement = Arrangement.spacedBy(Spacing.S)) {
                ActionButton(onClick = { linking = true }, modifier = Modifier.weight(1f).testTag("link-device")) {
                    Text(stringResource(R.string.devices_link_title))
                }
                SecondaryButton(
                    onClick = { joining = true },
                    modifier = Modifier.weight(1f).testTag("join-as-device"),
                ) {
                    Text(stringResource(R.string.devices_join_title))
                }
            }
        }
        item {
            Text(
                stringResource(R.string.devices_explainer),
                Modifier.padding(horizontal = Spacing.L),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (linking) LinkDeviceDialog(session, onDismiss = { linking = false })
    if (joining) JoinAsDeviceDialog(session, "", onDismiss = { joining = false })
}

/** One of the person's devices, which the person can unlink unless it is this one. */
@Composable
private fun DeviceRow(session: Session, device: DeviceInfo) {
    val scope = rememberCoroutineScope()
    Row(
        Modifier.fillMaxWidth()
            .padding(start = Spacing.L, end = Spacing.S, top = Spacing.XS, bottom = Spacing.XS)
            .testTag("device"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.L),
    ) {
        Icon(painterResource(R.drawable.ic_devices), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f).padding(vertical = Spacing.S)) {
            Text(device.name, style = MaterialTheme.typography.titleMedium)
            if (device.thisDevice) {
                Text(
                    stringResource(R.string.devices_this_device),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (!device.thisDevice) {
            TextButton(onClick = {
                scope.launch { runCatching { session.people.unlink(device) }.onFailure { session.fail(it) } }
            }) { Text(stringResource(R.string.devices_unlink)) }
        }
    }
}

/** A device asking to join the person, which the person lets in only when its screen shows the same code. */
@Composable
private fun WaitingDevice(session: Session, request: PendingJoin, scope: CoroutineScope) {
    val resources = LocalResources.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = Spacing.M, vertical = Spacing.S)
            .testTag("waiting-device"),
    ) {
        Column(Modifier.padding(Spacing.L), verticalArrangement = Arrangement.spacedBy(Spacing.S)) {
            Text(
                stringResource(R.string.devices_waiting_body, request.name),
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                request.code.orEmpty(),
                fontFamily = JetBrainsMono,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("waiting-code"),
            )
            ActionButton(onClick = {
                scope.launch {
                    runCatching { session.people.letIn(request) }
                        .onSuccess { session.notify(resources.getString(R.string.devices_let_in_notice)) }
                        .onFailure { session.fail(it) }
                }
            }, modifier = Modifier.fillMaxWidth().testTag("let-in-device")) {
                Text(stringResource(R.string.devices_let_in))
            }
        }
    }
}
