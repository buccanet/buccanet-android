plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "chat.buccanet.android"
    compileSdk = 37
    compileSdkMinor = 2

    defaultConfig {
        applicationId = "chat.buccanet.android"
        minSdk = 28
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            // The emulator reaches the Mac's relay through 10.0.2.2; src/debug allows its plain HTTP.
            // `-Pbuccanet.relay=http://10.0.2.2:<port>` points a debug build at another local relay.
            val relay = providers.gradleProperty("buccanet.relay").getOrElse("http://10.0.2.2:8758")
            buildConfigField("String", "RELAY_URL", "\"$relay\"")
        }
        release {
            buildConfigField("String", "RELAY_URL", "\"https://buccanet.laboetie.io\"")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    sourceSets["main"].kotlin.directories.add("src/main/generated")

    packaging {
        jniLibs.useLegacyPackaging = false
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.11.01")
    implementation(composeBom)
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.core:core:1.19.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    implementation("net.java.dev.jna:jna:5.19.1@aar")
    // Draws the contact link's QR code on the phone.
    implementation("com.google.zxing:core:3.5.4")
    // Scans a contact code through Play services, which needs no camera permission in the app.
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")

    testImplementation("junit:junit:4.13.2")

    androidTestImplementation(composeBom)
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test:rules:1.7.0")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
