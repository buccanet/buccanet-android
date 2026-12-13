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

### Contacts, direct chats and devices

The home screen has three tabs. Chats lists the rooms, the invitations from people who aren't contacts yet, and a notice when a device asks to join the person. Contacts copies the person's contact link, adds someone from theirs, and opens a direct chat with Message. Devices lists the person's devices, links a new one, joins another person's devices from a device link with a six digit code to compare, and unlinks. The app opens `https://app.buccanet.com` links to `/contact`, `/link/` and `/join/`.

`PeopleUiTest` covers them, one test per flow, each played against `bucca` on the Mac and given its links as instrumentation arguments. A test without its arguments returns at once. What the other side needs, such as the app's contact link, its device link or the code it shows, the test logs under the tag `buccanet-test` (`adb logcat -d -s buccanet-test`).

| Test | Arguments | What `bucca` does |
|---|---|---|
| `publishContactLink` | `name` | reads `CONTACT_LINK` and adds it with `bucca contact add` |
| `contactAndDirect` | `contact`, `peer`, `answer` | gives its `bucca contact link`, then answers in the direct chat the app opens |
| `acceptInvitation` | `from`, `answer` | `bucca dm` to the app, then answers once the app accepted and wrote |
| `linkDevice` | `device` | `bucca device join` with `DEVICE_LINK`; its code must equal `WAITING_CODE` |
| `joinAsDevice` | `link`, `peer`, `contact` | `bucca device link`, then `bucca device approve` with `DEVICE_CODE` |

One process owns a `bucca` profile at a time, so a profile that follows its rooms with `bucca tail` stops it before any other command.

### Reports and deleting this device

Report sits beside Block in a contact's and a member's more menu, and a long press on someone else's message opens Report message. The sheet takes a reason, optional details and Also block, on by default, and the relay keeps the report for the Buccanet maintainers. Profile holds Delete this device: the device leaves every room, the relay deletes what it holds for it, and the phone erases its keys and returns to onboarding.

`SafetyUiTest` covers them against `bucca` on the Mac, on a relay with reports (`buccanet-relay` 975302c or later):

| Test | Arguments | What `bucca` does |
|---|---|---|
| `reportContact` | `contact`, `peer` | gives its `bucca contact link`; the test reports it with Also block off and logs `CONTACT_LINK` |
| `reportMessage` | `peer`, `text` | adds `CONTACT_LINK`, opens a direct chat with `bucca dm`, sends `text`, and lets the app in |
| `deleteDevice` | `name` | nothing; the test logs `DEVICE_ID`, which the relay's `devices` collection no longer holds afterwards |

The relay's `reports` collection holds each report, with the quoted message for `reportMessage`.

### Push notifications

A closed app wakes through Firebase Cloud Messaging (`Push.kt`, `BuccanetMessagingService.kt`). `app/google-services.json` names the Firebase project `buccanet-push`; it holds identifiers only. The app registers its Firebase installation ID with the core, which seals it into a wake handle for each room and for the mailbox. When a text arrives, the relay hands the handle to the push gateway (`buccanet-push`), Google delivers an empty push, and the service runs one sync, so the core's `notifies` decides what shows. Each room's sheet sets how often it notifies, and a member's menu silences that member.

To try it, run a relay with the three `WAKE_` variables and a gateway whose `FCM_SERVICE_ACCOUNT_FILE` is a key of that project, install a debug build on an emulator with Google Play (`google_apis_playstore`), let a `bucca` profile into a room, send the app to the background and stop its process with `adb shell am kill chat.buccanet.android`, then send from `bucca`: the notification shows sender and text.

## Release and Google Play

The release build talks to the production relay, https://app.buccanet.com, and R8 shrinks it (`app/proguard-rules.pro` keeps the UniFFI bindings and JNA). `store/` packs the signed bundle, renders the listing's images from the app on an emulator and uploads both to Google Play; [store/PLAY.md](store/PLAY.md) gives the commands, the upload key and the Play Console steps. Everything the store scripts make, the screenshots included, goes to `store/build/`, which `.gitignore` names by path, so no image or bundle is committed.

## License

Copyright 2026 Ilan Ohayon. Licensed under the GNU Affero General Public License 3.0 ([LICENSE](LICENSE)). Contributions are welcome under the terms in [CONTRIBUTING.md](CONTRIBUTING.md).

The emoji picker searches by names and keywords in English and French from [Emojibase](https://emojibase.dev) (MIT licence, Miles Johnson), built on the Unicode CLDR annotations. `build-emoji-words.py` writes them into `app/src/main/res/raw/emoji_words.tsv` and `app/src/main/res/raw-fr/emoji_words.tsv` from the `emojibase-data` package.
