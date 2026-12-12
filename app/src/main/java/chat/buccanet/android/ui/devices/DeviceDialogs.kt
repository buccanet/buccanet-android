package chat.buccanet.android.ui.devices

import android.content.ClipData
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.res.stringResource
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.failureText
import chat.buccanet.android.ui.theme.ActionButton
import chat.buccanet.android.ui.theme.JetBrainsMono
import chat.buccanet.android.ui.theme.Spacing
import kotlinx.coroutines.launch

/** Makes a link that adds a new device to this person, and copies it. */
@Composable
fun LinkDeviceDialog(session: Session, onDismiss: () -> Unit) {
    var link by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<Int?>(null) }
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        runCatching { session.people.linkDevice() }.onSuccess { link = it }.onFailure { error = failureText(it) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.devices_link_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.S)) {
                Text(stringResource(R.string.devices_link_body))
                link?.let {
                    Text(
                        it,
                        fontFamily = JetBrainsMono,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.testTag("device-link"),
                    )
                }
                ErrorLine(error)
            }
        },
        confirmButton = {
            ActionButton(onClick = {
                val value = link ?: return@ActionButton
                scope.launch {
                    clipboard.setClipEntry(ClipData.newPlainText("Buccanet device link", value).toClipEntry())
                    onDismiss()
                }
            }, enabled = link != null, modifier = Modifier.testTag("copy-device-link")) {
                Text(stringResource(R.string.devices_copy_link))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_close)) } },
    )
}

/**
 * Asks to join a person's devices from a device link, then shows the code to compare. It closes
 * once the other device let this one in, which the person's device list shows.
 */
@Composable
fun JoinAsDeviceDialog(session: Session, initial: String, onDismiss: () -> Unit) {
    val state by session.state.collectAsState()
    var link by remember { mutableStateOf(initial) }
    var code by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<Int?>(null) }
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current
    val alone = remember { state.devices.size }
    LaunchedEffect(code, state.devices.size) {
        if (code != null && state.devices.size > alone) {
            session.notify(resources.getString(R.string.devices_joined_notice))
            onDismiss()
        }
    }
    val title = if (code == null) R.string.devices_join_title else R.string.devices_check_code_title
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = { JoinAsDeviceBody(link, onLink = { link = it }, code = code, error = error) },
        confirmButton = {
            if (code == null) {
                ActionButton(onClick = {
                    scope.launch {
                        runCatching { session.people.joinAsDevice(link.trim()) }
                            .onSuccess { code = it }
                            .onFailure { error = failureText(it) }
                    }
                }, enabled = link.isNotBlank(), modifier = Modifier.testTag("ask-device")) {
                    Text(stringResource(R.string.devices_join))
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_close)) } },
    )
}

/** The device link field before asking, then the code to compare with the other device. */
@Composable
private fun JoinAsDeviceBody(link: String, onLink: (String) -> Unit, code: String?, @StringRes error: Int?) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.S)) {
        if (code == null) {
            OutlinedTextField(
                link,
                onLink,
                label = { Text(stringResource(R.string.devices_link_label)) },
                singleLine = true,
                modifier = Modifier.testTag("device-link-input"),
            )
            Text(stringResource(R.string.devices_join_body), style = MaterialTheme.typography.bodySmall)
        } else {
            Text(
                code,
                fontFamily = JetBrainsMono,
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.testTag("device-code"),
            )
            Text(stringResource(R.string.devices_check_code_body))
        }
        ErrorLine(error)
    }
}

/** The failure of the last try, in the error colour, when there is one. */
@Composable
private fun ErrorLine(@StringRes error: Int?) {
    error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
}
