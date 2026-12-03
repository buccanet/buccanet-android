package chat.buccanet.android.ui.devices

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import chat.buccanet.android.Session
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
    LazyColumn(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(waiting, key = { it.requestId }) { request -> WaitingDevice(session, request, scope) }
        items(state.devices, key = { it.deviceId }) { device -> DeviceRow(session, device) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { linking = true }, modifier = Modifier.weight(1f).testTag("link-device")) { Text("Link a device") }
                OutlinedButton(onClick = { joining = true }, modifier = Modifier.testTag("join-as-device")) { Text("Join as a device") }
            }
        }
        item {
            Text(
                "A linked device shares your contacts and direct chats. Link one from here, then let it in once both screens show the same code.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (linking) LinkDeviceDialog(session, onDismiss = { linking = false })
    if (joining) JoinAsDeviceDialog(session, "", onDismiss = { joining = false })
}

@Composable
private fun DeviceRow(session: Session, device: DeviceInfo) {
    val scope = rememberCoroutineScope()
    Row(Modifier.fillMaxWidth().testTag("device"), verticalAlignment = Alignment.CenterVertically) {
        Text(device.name + if (device.thisDevice) " (this device)" else "", Modifier.weight(1f))
        if (!device.thisDevice) {
            TextButton(onClick = {
                scope.launch { runCatching { session.people.unlink(device) }.onFailure { session.notify(it.message.orEmpty()) } }
            }) { Text("Unlink") }
        }
    }
}

/** A device asking to join the person: let it in only when its screen shows the same code. */
@Composable
private fun WaitingDevice(session: Session, request: PendingJoin, scope: CoroutineScope) {
    Column(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp)).padding(12.dp)
            .testTag("waiting-device"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("${request.name} asks to be one of your devices. Its screen shows")
        Text(request.code.orEmpty(), fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.testTag("waiting-code"))
        Button(onClick = {
            scope.launch {
                runCatching { session.people.letIn(request) }
                    .onSuccess { session.notify("Let in. It becomes one of your devices in a moment.") }
                    .onFailure { session.notify(it.message.orEmpty()) }
            }
        }, modifier = Modifier.fillMaxWidth().testTag("let-in-device")) { Text("The codes match, let it in") }
    }
}
