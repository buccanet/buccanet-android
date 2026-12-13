package chat.buccanet.android

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import chat.buccanet.android.ui.BuccanetApp
import chat.buccanet.android.ui.theme.windowTheme

/** The one screen of the app; a FragmentActivity, which the phone's unlock prompt for locked rooms needs. */
class MainActivity : FragmentActivity() {
    private val app get() = application as BuccanetApplication
    private val session get() = app.session

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(windowTheme(app.appearance.preset.value))
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            session.ensureStarted()
            openLink(intent)
            openRoom(intent)
        }
        setContent { BuccanetApp(session, app.appearance, app.wallpapers) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openLink(intent)
        openRoom(intent)
    }

    override fun onStart() {
        super.onStart()
        session.foreground = true
    }

    override fun onStop() {
        session.foreground = false
        super.onStop()
    }

    /** A notification names the room it is about. */
    private fun openRoom(intent: Intent?) {
        intent?.getStringExtra(Alerts.ROOM)?.let(session::show)
    }

    /** A contact, device or invite link opened from elsewhere; the whole link keeps its `#` fragment. */
    private fun openLink(intent: Intent?) {
        val link = intent?.takeIf { it.action == Intent.ACTION_VIEW }?.dataString ?: return
        session.open(link)
    }
}
