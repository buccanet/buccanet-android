package chat.buccanet.android

import android.app.Application

class BuccanetApplication : Application() {
    val session: Session by lazy { Session(SecureStore(this), BuildConfig.RELAY_URL, Alerts(this)) }
}
