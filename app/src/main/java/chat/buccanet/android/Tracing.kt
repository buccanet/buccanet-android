package chat.buccanet.android

import android.os.Trace

/**
 * Marks a moment in the system trace, read with `atrace` to time the app against its budgets: a room's history on
 * screen, a text the person sent on screen. Nothing leaves the phone.
 */
fun traceMoment(name: String) {
    Trace.beginSection(name)
    Trace.endSection()
}

/** Runs [block] as a section named [name] of the system trace, so `atrace` shows how long it took. */
inline fun <T> traced(name: String, block: () -> T): T {
    Trace.beginSection(name)
    try {
        return block()
    } finally {
        Trace.endSection()
    }
}
