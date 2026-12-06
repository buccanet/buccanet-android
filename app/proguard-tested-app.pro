# The storeScreens build, which StoreScreensTest (store/render.mjs) runs against. The test APK leaves out every
# library the app already holds and calls the app's copy, so R8 keeps here the code AndroidX Test and UI Automator
# call in the libraries the two APKs share. Without these rules, R8 removes or renames that code, and the runner stops
# on a class the app no longer holds. The release build has none of these rules.

# The Kotlin runtime, which UI Automator and the test are written in.
-keep class kotlin.** { *; }
-keep class kotlinx.coroutines.** { *; }

# The libraries AndroidX Test's runner and UI Automator call in the app.
-keep class androidx.tracing.** { *; }
-keep class androidx.lifecycle.** { *; }
-keep class androidx.concurrent.futures.** { *; }
-keep class com.google.common.util.concurrent.ListenableFuture { *; }
