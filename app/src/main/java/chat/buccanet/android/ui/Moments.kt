package chat.buccanet.android.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import chat.buccanet.android.traceMoment

/** Marks [name] in the system trace once the frame that shows [key] is composed. */
@Composable
fun TraceShown(name: String, key: Any?) {
    if (key == null) return
    LaunchedEffect(key) { traceMoment(name) }
}
