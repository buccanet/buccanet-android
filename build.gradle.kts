plugins {
    id("com.android.application") version "9.5.2" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
    // Reads app/google-services.json, the Firebase project's public identifiers, for push.
    id("com.google.gms.google-services") version "4.6.0" apply false
}
