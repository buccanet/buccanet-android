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

## Test

The app speaks protocol v2 (`/api/v2`), so it needs a relay built on the same core. A debug build reaches the relay on the Mac through `10.0.2.2:8758`; `-Pbuccanet.relay=http://10.0.2.2:<port>` points it at another port. `createRoomAndSend` onboards, creates a room and sends a message. `joinByLinkAndReply` runs only with an invite: it joins the room, waits for the history share, replies, and waits for a live answer when `answer` names a word of it.

The other side of the room is the `bucca` CLI on the Mac, as its admin:

```
export BUCCANET_HOME=$PWD/.tmp/bucca-home BUCCANET_RELAY=http://127.0.0.1:8758
bucca init admin --name "CLI Admin" --kind human
room=$(bucca create -p admin --title "Crossplatform chat")
bucca send -p admin $room "History from the CLI"
bucca invite -p admin $room
bucca tail -p admin
```

The invite is the whole link with its `#` fragment, which carries the room admins' request keys; the test fails when the fragment is missing. `am instrument` splits arguments on spaces, so `room` and `answer` are single words. With the debug and test APKs installed:

```
adb shell "am instrument -w -e class 'chat.buccanet.android.BuccanetUiTest#joinByLinkAndReply' \
  -e invite '<link>' -e room Crossplatform -e answer Ahoy chat.buccanet.android.test/androidx.test.runner.AndroidJUnitRunner"
```

While the test waits for the room, `bucca tail` shows the join request and `bucca approve -p admin $room <request id>` lets the app in. Once the tail shows the app's reply, `bucca send -p admin $room "Ahoy from the CLI"` is the answer the test waits for.

## License

Proprietary. Copyright 2026 Ilan Ohayon. All rights reserved.
