package chat.buccanet.android.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.ui.theme.Buccanet
import chat.buccanet.android.ui.theme.Spacing

/**
 * The session's notice as a snackbar: what an action did, or why it failed. It stays until the
 * person closes it or a newer notice replaces it.
 */
@Composable
fun NoticeHost(session: Session) {
    val state by session.state.collectAsState()
    val host = remember { SnackbarHostState() }
    val notice = state.notice
    LaunchedEffect(notice) {
        if (notice == null) {
            host.currentSnackbarData?.dismiss()
            return@LaunchedEffect
        }
        val result = host.showSnackbar(notice, withDismissAction = true, duration = SnackbarDuration.Indefinite)
        if (result == SnackbarResult.Dismissed) session.dismissNotice()
    }
    SnackbarHost(host) { data -> NoticeBar(data) }
}

/** Everyday: the dark inverse bar of the phone. Terminal: a phosphor outlined box in the monospace face. */
@Composable
private fun NoticeBar(data: SnackbarData) {
    val colors = MaterialTheme.colorScheme
    val terminal = Buccanet.terminal
    val shape = MaterialTheme.shapes.small
    val ink = if (terminal) colors.onSurface else colors.inverseOnSurface
    val outline = if (terminal) Modifier.border(1.dp, colors.primary, shape) else Modifier
    Snackbar(
        modifier = Modifier.padding(Spacing.M).then(outline).testTag("notice"),
        dismissAction = {
            IconButton(onClick = data::dismiss) {
                Icon(painterResource(R.drawable.ic_close), stringResource(R.string.notice_close))
            }
        },
        shape = shape,
        containerColor = if (terminal) colors.surfaceContainerHigh else colors.inverseSurface,
        contentColor = ink,
        dismissActionContentColor = if (terminal) colors.primary else ink,
    ) {
        Text(data.visuals.message, style = MaterialTheme.typography.bodyMedium)
    }
}
