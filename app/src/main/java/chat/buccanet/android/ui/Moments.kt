package chat.buccanet.android.ui

import android.os.Trace
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect

/**
 * Marks a moment in the system trace, read with `atrace` to time the app against its budgets: a room's history on
 * screen, a text the person sent on screen. Nothing leaves the phone.
 */
fun traceMoment(name: String) {
    Trace.beginSection(name)
    Trace.endSection()
}

/** Marks [name] in the system trace once the frame that shows [key] is composed. */
@Composable
fun TraceShown(name: String, key: Any?) {
    if (key == null) return
    LaunchedEffect(key) { traceMoment(name) }
}
