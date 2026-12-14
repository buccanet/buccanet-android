plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.gms.google-services")
}

android {
    namespace = "chat.buccanet.android"
    compileSdk = 37
    compileSdkMinor = 2

    // The NDK of build-core.sh, which strips the core's library and extracts its symbols for the release bundle.
    ndkVersion = "27.1.12297006"

    defaultConfig {
        applicationId = "chat.buccanet.android"
        minSdk = 28
        targetSdk = 37
        versionCode = 3
        versionName = "0.3.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // build-core.sh builds the core for arm64 alone, so the app ships JNA's dispatch library for arm64 alone,
        // and Google Play offers it to arm64 phones.
        ndk { abiFilters += "arm64-v8a" }
    }

    // The arm64 build above is deliberate: ChromeOS on x86_64 is not a target.
    lint { disable += "ChromeOsAbiSupport" }

    // The upload key Google Play takes each release from (Play App Signing signs what it ships). Its keystore and
    // passwords come from the environment of the Gradle run, which ~/.config/buccanet-android/.env holds on the
    // operator's Mac (store/PLAY.md); a run without them builds an unsigned release.
    val uploadKeystore = providers.environmentVariable("BUCCANET_UPLOAD_KEYSTORE").orNull
    if (uploadKeystore != null) {
        signingConfigs.create("upload") {
            storeFile = file(uploadKeystore)
            storePassword = providers.environmentVariable("BUCCANET_UPLOAD_KEYSTORE_PASSWORD").get()
            keyAlias = providers.environmentVariable("BUCCANET_UPLOAD_KEY_ALIAS").get()
            keyPassword = providers.environmentVariable("BUCCANET_UPLOAD_KEY_PASSWORD").get()
        }
    }

    // A local relay for the debug and storeScreens builds: the emulator reaches the Mac's through 10.0.2.2, and
    // src/debug/res allows its plain HTTP. `-Pbuccanet.relay=http://10.0.2.2:<port>` names another port.
    val localRelay = providers.gradleProperty("buccanet.relay").getOrElse("http://10.0.2.2:8758")

    buildTypes {
        // Debug builds carry the pseudo locales en-XA and ar-XB, to check long words and a right to left layout.
        debug {
            buildConfigField("String", "RELAY_URL", "\"$localRelay\"")
            isPseudoLocalesEnabled = true
        }
        // The production relay, which the web app serves from the same origin. R8 shrinks and obfuscates the
        // build, and store/pack.mjs keeps its mapping beside the bundle for Google Play's crash reports.
        release {
            buildConfigField("String", "RELAY_URL", "\"https://app.buccanet.com\"")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("upload")
            // The core's symbol table goes in the bundle, which Google Play reads native crashes with; the library
            // the phone installs is stripped.
            ndk { debugSymbolLevel = "SYMBOL_TABLE" }
        }
        // The build the Google Play screenshots come from (store/render.mjs): the release build, shrunk the same
        // way, pointed at a local relay and signed with the debug key so it installs on an emulator. Gradle builds
        // its instrumentation tests with -Pbuccanet.testBuildType=storeScreens, and proguard-tested-app.pro keeps
        // what those tests call in the app.
        create("storeScreens") {
            initWith(getByName("release"))
            buildConfigField("String", "RELAY_URL", "\"$localRelay\"")
            signingConfig = signingConfigs.getByName("debug")
            proguardFile("proguard-tested-app.pro")
            testProguardFiles("proguard-android-test.pro")
        }
    }
    testBuildType = providers.gradleProperty("buccanet.testBuildType").getOrElse("debug")

    buildFeatures {
        compose = true
        buildConfig = true
    }

    sourceSets["main"].kotlin.directories.add("src/main/generated")
    sourceSets["storeScreens"].res.directories.add("src/debug/res")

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
    // Locked rooms open after the phone's own biometric or screen lock check, which needs a FragmentActivity.
    implementation("androidx.biometric:biometric:1.4.0")
    implementation("androidx.fragment:fragment-ktx:1.9.1")
    // Voice messages and videos play through ExoPlayer; videos are made H.264 within the size limit by Transformer.
    implementation("androidx.media3:media3-exoplayer:1.11.1")
    implementation("androidx.media3:media3-transformer:1.11.1")
    implementation("androidx.media3:media3-effect:1.11.1")
    implementation("androidx.media3:media3-common:1.11.1")
    // The full screen viewer plays videos in Media3's PlayerView with its controls.
    implementation("androidx.media3:media3-ui:1.11.1")
    // Push: Firebase Cloud Messaging wakes the closed app with an empty message (P4).
    implementation(platform("com.google.firebase:firebase-bom:35.3.0"))
    implementation("com.google.firebase:firebase-messaging")

    testImplementation("junit:junit:4.13.2")

    androidTestImplementation(composeBom)
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test:rules:1.7.0")
    androidTestImplementation("androidx.test.uiautomator:uiautomator:2.4.1")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
