package chat.buccanet.android.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import chat.buccanet.android.R
import chat.buccanet.android.Session
import kotlinx.coroutines.delay

/** How long the stream may be closed before the app says so, so a quick reconnection shows nothing. */
private const val QUIET_MS = 2_000L

/**
 * What the app says about its link to the relay: nothing while the stream is open, Connecting while the phone has a
 * network and the relay is not reached yet, and Waiting for network while the phone has none. The app works on its
 * saved state in both cases and catches up by itself once the relay answers.
 */
@Composable
fun connectionLine(session: Session): String? {
    val state by session.state.collectAsState()
    val online by session.connectivity.online.collectAsState()
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(state.live) {
        shown = false
        if (state.live) return@LaunchedEffect
        delay(QUIET_MS)
        shown = true
    }
    return when {
        state.live || !shown -> null
        online -> stringResource(R.string.connection_connecting)
        else -> stringResource(R.string.connection_offline)
    }
}
