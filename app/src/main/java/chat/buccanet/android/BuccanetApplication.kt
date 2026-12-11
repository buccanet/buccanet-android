package chat.buccanet.android

import android.app.Application
import chat.buccanet.android.ui.theme.AppearanceStore

class BuccanetApplication : Application() {
    val session: Session by lazy { Session(this, SecureStore(this), BuildConfig.RELAY_URL, Alerts(this)) }
    val appearance: AppearanceStore by lazy { AppearanceStore(this) }
}
