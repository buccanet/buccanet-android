package chat.buccanet.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import chat.buccanet.android.ui.BuccanetApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val session = (application as BuccanetApplication).session
        if (savedInstanceState == null) session.boot()
        setContent { BuccanetApp(session) }
    }
}
