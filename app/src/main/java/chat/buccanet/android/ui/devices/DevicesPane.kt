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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.ui.theme.ActionButton
import chat.buccanet.android.ui.theme.JetBrainsMono
import chat.buccanet.android.ui.theme.SecondaryButton
import chat.buccanet.android.ui.theme.SectionTitle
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
        item { SectionTitle("Your devices") }
        items(state.devices, key = { it.deviceId }) { device -> DeviceRow(session, device) }
        item {
            Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionButton(onClick = { linking = true }, modifier = Modifier.weight(1f).testTag("link-device")) { Text("Link a device") }
                SecondaryButton(onClick = { joining = true }, modifier = Modifier.weight(1f).testTag("join-as-device")) {
                    Text("Join as a device")
                }
            }
        }
        item {
            Text(
                "A linked device shares your contacts and direct chats. Link one from here, then let it in once both screens show the same code.",
                Modifier.padding(horizontal = 16.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (linking) LinkDeviceDialog(session, onDismiss = { linking = false })
    if (joining) JoinAsDeviceDialog(session, "", onDismiss = { joining = false })
}

@Composable
private fun DeviceRow(session: Session, device: DeviceInfo) {
    val scope = rememberCoroutineScope()
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp).testTag("device"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(painterResource(R.drawable.ic_devices), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
            Text(device.name, style = MaterialTheme.typography.titleMedium)
            if (device.thisDevice) {
                Text("This device", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (!device.thisDevice) {
            TextButton(onClick = {
                scope.launch { runCatching { session.people.unlink(device) }.onFailure { session.fail(it) } }
            }) { Text("Unlink") }
        }
    }
}

/** A device asking to join the person: let it in only when its screen shows the same code. */
@Composable
private fun WaitingDevice(session: Session, request: PendingJoin, scope: CoroutineScope) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).testTag("waiting-device"),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("${request.name} asks to be one of your devices. Its screen shows", style = MaterialTheme.typography.bodyLarge)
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
                        .onSuccess { session.notify("Let in. It becomes one of your devices in a moment.") }
                        .onFailure { session.fail(it) }
                }
            }, modifier = Modifier.fillMaxWidth().testTag("let-in-device")) { Text("The codes match, let it in") }
        }
    }
}
