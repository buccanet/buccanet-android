# Buccanet for Android

The native Android app in Kotlin and Jetpack Compose. The Rust core is built from `vendor/buccanet` for arm64, and the device keys are sealed by the Android Keystore.

## Build

Needs the Android SDK and NDK, Rust with the `aarch64-linux-android` target, `cargo-ndk`, JDK 21 and `uv`.

```
git submodule update --init
./build-core.sh                  # core into app/src/main/jniLibs, Kotlin bindings, launcher icons
./gradlew assembleDebug
./gradlew connectedDebugAndroidTest   # UI tests on a device or emulator, against a relay on 8758
```

## License

Proprietary. Copyright 2026 Ilan Ohayon. All rights reserved.
