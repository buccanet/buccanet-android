package chat.buccanet.android

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import chat.buccanet.android.ui.BuccanetApp

class MainActivity : ComponentActivity() {
    private val session get() = (application as BuccanetApplication).session

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            session.boot()
            openLink(intent)
        }
        setContent { BuccanetApp(session) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openLink(intent)
    }

    /** A contact, device or invite link opened from elsewhere; the whole link keeps its `#` fragment. */
    private fun openLink(intent: Intent?) {
        val link = intent?.takeIf { it.action == Intent.ACTION_VIEW }?.dataString ?: return
        session.open(link)
    }
}
