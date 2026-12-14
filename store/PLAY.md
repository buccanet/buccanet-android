# Buccanet on Google Play

Buccanet for Android (package `chat.buccanet.android`, app ID 4972799397757100590 in the Play Console of developer account 6542208391737425221, EMMANUEL MANAGEMENT SAS) reaches Google Play through three scripts of this folder. The texts of the listing are in `store/listing.json`, and every file the scripts make goes to `store/build/play`, which git ignores, screenshots included. Run `npm install` in `store/` once.

1. `npm run pack` builds the core of `vendor/buccanet` (`build-core.sh`), then the release bundle signed with the upload key of `~/.config/buccanet-android/.env`, copied to `store/build/play/buccanet-<version>.aab`. R8 shrinks and obfuscates the release build (`app/build.gradle.kts`, `app/proguard-rules.pro`), and its mapping goes beside the bundle as `buccanet-<version>-mapping.txt`. The release build talks to the production relay, https://app.buccanet.com.
2. `ANDROID_SERIAL=<emulator> npm run render` takes the screens from the app on that emulator (see below), then draws the 512 pixel icon from the core's master icon, the 1024 by 500 feature graphic and five phone screenshots of 1080 by 1920 from `store/play.html`. `npm run render -- --frames-only` draws the images again from the screens already in `store/build/play/captures`.
3. `npm run upload -- --dry-run` checks the texts, the bundle, its mapping and the images against Play's limits without calling Google. `npm run upload` then opens an edit, sends the bundle with its mapping as the deobfuscation file of the bundle's version code, or reuses the bundle Play already holds with the same bytes, whose mapping Play no longer accepts once an earlier edit added it, puts the bundle on the production track as a full rollout with the version's release notes, writes the listing's texts, contact email and website, replaces the icon, the feature graphic and the screenshots, and commits the edit. The track is the `track` of `store/listing.json`. Google then reviews the release, and since managed publishing is off it reaches every user as soon as Google approves it. `-- --draft` leaves the release as a draft.

The Gradle runs need a JDK 21 in `JAVA_HOME` and the Android SDK in `ANDROID_HOME`, for example `JAVA_HOME=/opt/homebrew/opt/openjdk@21 ANDROID_HOME=/opt/homebrew/share/android-commandlinetools`.

## The upload key

`~/.config/buccanet-android/upload.jks` holds the upload key, alias `buccanet-upload`, RSA 4096, valid until 6 December 2056, owner `CN=Buccanet, O=EMMANUEL MANAGEMENT SAS, C=FR`. Its certificate SHA-256 is `01:50:DA:52:53:8A:60:04:E4:5A:B0:77:53:A6:8E:B1:DC:AD:D7:79:4F:69:48:F4:7C:2A:8E:6D:F9:D7:DB:2E`. `~/.config/buccanet-android/.env` holds `BUCCANET_UPLOAD_KEYSTORE`, `BUCCANET_UPLOAD_KEYSTORE_PASSWORD`, `BUCCANET_UPLOAD_KEY_ALIAS` and `BUCCANET_UPLOAD_KEY_PASSWORD`. Both files have mode 600, and `~/.secrets/mac/ilan/` holds a sealed copy of each (`Users__ilan__.config__buccanet-android__upload.jks.sops.json` and `Users__ilan__.config__buccanet-android__.env.sops.json`). A Gradle run without these variables builds an unsigned release, which Play refuses.

## Native libraries

The bundle carries the core (`libbuccanet_ffi.so`), JNA's `libjnidispatch.so` and Compose's `libandroidx.graphics.path.so`, for arm64 alone: `build-core.sh` builds the core for `arm64-v8a`, and `abiFilters` keeps JNA's other architectures out, so Play offers the app to arm64 phones. Each library is aligned on 16 KB pages. The core's release profile strips its symbols (`strip = true` in `vendor/buccanet/Cargo.toml`), so `build-core.sh` builds the Android library with `CARGO_PROFILE_RELEASE_STRIP=false`. The release build type sets `ndk { debugSymbolLevel = "SYMBOL_TABLE" }` with the NDK of `ndkVersion`: Gradle strips the libraries it packs and puts their symbol tables in the bundle, under `BUNDLE-METADATA/com.android.tools.build.debugsymbols`, where Play reads them for native crashes. Since version 0.3.0 the bundle uploads them with no separate file.

`RECORD_AUDIO` alone makes Play require a microphone, which took one phone and four tablets out of the devices that could install version code 3. The manifest declares `android.hardware.microphone` with `required="false"`, and on a device without a microphone the composer shows Send alone.

## The emulator for the screens

The screens come from the `storeScreens` build: the release build, shrunk by R8 the same way, pointed at a local relay and signed with the debug key. `StoreScreensTest` (`app/src/androidTest`) runs it in four phases, and `store/cast.mjs` plays Jonah, Priya and their agent Scout between them, each a `bucca` profile driven through `bucca mcp`. The phone creates the device of Maya, adds Priya and Jonah by their friend names, joins the rooms they invite it to, then starts again, opens Release night, answers, and waits for Scout's step. The phone starts again because the core, as of `138d17f`, delivers an agent's presence and step only in the rooms its stream followed when it opened. The relay runs on port 8766 (`BUCCANET_STORE_RELAY_PORT` names another) on a fresh MongoDB database that the script drops at the end. `buccanet-relay` and `bucca` come from `../.cargo-target/release` (`BUCCANET_BIN` names another folder), and MongoDB listens on 127.0.0.1:27017. The status bar shows 10:00 in the system's demo mode, and while the script runs it turns off the on screen keyboards and the heads up notifications, then puts them back. Create a headless emulator of its own, so no other device is touched:

```sh
avdmanager create avd -n buccanet-play-36 -k "system-images;android-36;google_apis_playstore;arm64-v8a" -d pixel_9
$ANDROID_HOME/emulator/emulator -avd buccanet-play-36 -port 5596 -no-window -gpu swiftshader_indirect -no-audio -no-snapshot &
ANDROID_SERIAL=emulator-5596 npm run render
adb -s emulator-5596 emu kill && avdmanager delete avd -n buccanet-play-36
```

## In the Play Console

The API creates neither the app nor its first release. These steps are taken once.

1. **The app.** Done on 6 December 2026: Buccanet, default language English (United States), App, Free, with the Developer Program Policies and the US export laws declarations accepted. The developer account is EMMANUEL MANAGEMENT SAS, an organisation, so Google asks for no closed test of 12 testers.
2. **The service account.** Done on 7 December 2026: `play-release@tensorpass-plan.iam.gserviceaccount.com`, whose key is `~/.config/google-play/service-account.json`, has these permissions on Buccanet in Users and permissions, App permissions: Edit and delete draft apps, Release apps to testing tracks, Manage testing tracks and edit tester lists, and Manage store presence, which brings Manage policy declarations with it. Since 14 December 2026 it also has Release to production, exclude devices, and use Play App Signing, nine permissions in all, so `npm run upload` releases to production. Without Buccanet in its App permissions the API answers 403 to a new edit. Until the app's first production release Play counts it as a draft app, and without Edit and delete draft apps the API answers 403 to the validation of an edit that changes the listing or the contact details.
3. **The first bundle and Play App Signing.** Done on 6 December 2026: version code 1 is on the internal track, rolled out. In Test and release, Testing, Internal testing, create a release and upload `store/build/play/buccanet-0.1.0.aab` from `npm run pack` (version code 1, core `138d17f`, with Report and Delete this device). Play takes the bundle's package name for good and offers Play App Signing with a key Google generates: accept it. The upload key is the one above. Save the release as a draft: `npm run upload -- --draft` fills it and reuses this bundle.
4. **The App Links certificate.** Done on 7 December 2026: the app signing key's SHA-256 is `59:35:FC:3E:98:93:4D:4E:5E:1A:6F:CB:B2:2F:8A:D3:C9:F5:6E:4A:CE:C7:16:11:89:A8:2B:0B:A0:45:71:F9`, and `public/.well-known/assetlinks.json` of buccanet-web lists it beside the upload key's. In Test and release, App integrity, App signing, copy the SHA-256 of the app signing key. The `assetlinks.json` of https://app.buccanet.com needs it beside the upload key's, so Android verifies the links to `/contact`, `/link/` and `/join/` that the manifest declares with `autoVerify`.
5. **The testers.** In Internal testing, Testers, add a list with the owner's Google account, then open the release's opt in link on the phone.
6. **The store settings.** Done on 7 December 2026. In Store presence, Store settings, set the category to Communication. The contact email and the website come from `npm run upload`.
7. **App content.** Done on 7 December 2026, with the trader status of the account confirmed for the app and https://buccanet.com/terms as its Terms of Service. Answer each declaration of Policy and programs, App content, as the sections below give them.
8. **The release.** Since 14 December 2026 every release goes straight to production, by the owner's decision: raise `versionCode` and `versionName` in `app/build.gradle.kts`, write the version's release notes in `store/listing.json`, run `npm run pack`, `npm run upload -- --dry-run`, then `npm run upload`. The release is a full rollout in every country Play serves, and Google reviews it before it goes live.

9. **Production.** Done on 7 December 2026: version code 1 (0.1.0) went to the production track in every country Play serves, France included, and the 12 changes went to Google for review. The organization account needs no closed test and no tester list for this. Until 14 December 2026 the service account had no production permission, so versions 0.1.0, 0.2.0 and 0.3.0 reached production through the Console. Later versions reach it through `npm run upload`.
10. **Version 0.2.0.** On 10 December 2026 version code 2 (0.2.0, push through Firebase Cloud Messaging) went up with `npm run upload` to the internal track, then to production in the Console (Production, Create new release, Add from library, 100% of every targeted country), and went to Google for review with the listing's new description. Before it, the release build woke from a closed state on an emulator against the production relay and its push gateway. The Firebase project `buccanet-push` restricts its Android API key to the Firebase Installations API and the FCM Registration API.
11. **Version 0.3.0.** On 14 December 2026 version code 3 (0.3.0, core `f621179`: direct chats with Contact info and Delete chat, private replies, privacy audiences, drafts that keep their reply, join requests that survive a restart, notices that leave the newest message in view) went up with `npm run upload` to the internal track, rolled out. Production then had version code 2. The API refused to commit version code 3 on the production track with 403 PERMISSION_DENIED, since the service account has no production permission, so the owner made its production release in the Console the same day (Production, Create new release, Add from library, version code 3, a full rollout), and it went to Google for review. Managed publishing is off, so it goes live once Google approves it. On the same day an edit that put version code 3 on the production track passed the API's validation and was deleted without a commit; the earlier 403 came at the commit, so the next release's commit is the first through the new permission.

Two parts outside this repository were done before the production review:

1. **The privacy policy.** Since 7 December 2026, https://buccanet.com/privacy has a section on the iPhone, Mac and Android apps: the keys sealed by the Android Keystore and kept out of backups, since 10 December 2026 the empty Firebase push that wakes the closed app, the wake handles the relay keeps and what Google receives, the code scanner of Google Play services, reports, and Delete this device under Deleting your data. It has named EMMANUEL MANAGEMENT SAS as the publisher of the store apps since 6 December 2026 (buccanet-site, `features/product/constants/privacy.ts`).
2. **The terms.** https://buccanet.com/terms, which the app links from onboarding and from Profile, answers 200 since 7 December 2026.

## Answers to the declarations

### Privacy policy

https://buccanet.com/privacy

### Ads

No. The app shows no ads.

### App access

All functionality is available without special access. Buccanet has no accounts: the reviewer opens the app, types any name and taps Start chatting, and the phone creates its own keys and registers its device on https://app.buccanet.com. New room, then Invite to this room, makes an invite link; Contacts, Add a friend takes a friend name made by another device.

### Content rating

Category: Social or communication. Every question about violence, fear, sexuality, language, controlled substances, crude humour and gambling: No. Users interact with each other or exchange content: Yes, in rooms and direct chats, end to end encrypted. Each person can block another and report a person or a message from the app, and the Buccanet maintainers review each report within 24 hours. Users share their location: No. The app sells digital goods: No. The app gives unrestricted access to the internet: No. The app's own features generate content with AI: No. The agents in a room are members that other people run on their own computers, and their messages reach the app as any member's do.

### Target audience

18 and over. Buccanet is a tool for people who run AI agents and talk with them, its privacy policy says it is not directed at children, it asks for no age, and anyone with an invite link or a friend name can reach the person.

### Data safety

The answers come from the code as of 6 December 2026 (core `138d17f`). Google does not count as collected the data that is unreadable by anyone other than the sender and the recipients as a result of end to end encryption (https://support.google.com/googleplay/android-developer/answer/10787469). Messages, photos, names in rooms, join requests, invitations, presence, typing and read positions travel sealed with MLS or with keys only the members hold, so they are left out (`vendor/buccanet/docs/PRIVACY.md`).

1. Does the app collect or share any of the required user data types? Yes.
2. Is all of the user data collected by the app encrypted in transit? Yes. The release build reaches the relay over https alone (`res/xml/network_security_config.xml` refuses plain HTTP), and ML Kit sends its logs over https.
3. Account creation: Other. The app creates no username or password: the phone registers a device key with the relay under the name the person types, and the person behind it holds contacts, a mailbox and friend names.
4. Account deletion: in the app, Profile, Delete this device: the device leaves every room, the relay deletes its registration, and the last device of a person deletes the person's mailbox and friend names (`vendor/buccanet/docs/PRIVACY.md`, Deleting a device). The web address Play asks for is https://buccanet.com/privacy#deletion, which today says how to leave a room and to write to hello@buccanet.com. Before production its Deleting your data section should name Delete this device in the app and keep the email route for someone who no longer has the app. Deletion of some data without deleting the account: Yes, by leaving a room, and sealed messages expire after 30 days.

The data types, none of them shared:

| Data type | What it is | Where it goes | Required | Purposes | Processed ephemerally |
| --- | --- | --- | --- | --- | --- |
| Device or other IDs | The device's random id and public signing key, which the relay stores to deliver its messages; and the identifiers ML Kit logs | The relay at app.buccanet.com; Google, for ML Kit | Required | App functionality; Analytics (ML Kit) | No |
| Personal info, Name | The name the person chose, inside the card a friend name leaves on the relay for 10 minutes at most. The card is sealed under a key the friend name derives, which a relay could guess (`PRIVACY.md`, Limits), so it is declared | The relay at app.buccanet.com | Optional, only when the person makes a friend name | App functionality | No |
| Personal info, Name; Personal info, User IDs; Messages, Other in-app messages | A report the person files: the reported person's name, person id and device ids, the reason, the person's own words and the messages it chose to quote, in plaintext. The relay keeps it 180 days for the Buccanet maintainers (`PRIVACY.md`, What a report reveals) | The relay at app.buccanet.com, and the maintainers by email | Optional, only when the person sends a report | Fraud prevention, security and compliance | No |
| Device or other IDs | The app's Firebase installation ID, which Google uses to deliver the empty push that wakes the closed app. The app seals it to the push gateway inside each wake handle it leaves with the relay (`PRIVACY.md`, Push), and the gateway hands it to Google with no room or message | Google, through Buccanet's push gateway | Required for pushes; a phone without Google Play services gets none | App functionality | No |
| App info and performance, Diagnostics | The device's model and OS version, the app's package and version, performance metrics and error codes that ML Kit logs for Scan a code (https://developers.google.com/ml-kit/android-data-disclosure) | Google | Required | Analytics | No |

ML Kit's page says it transfers this data to no third party. The app has no analytics or crash reporting of its own.

### Camera

The app declares no camera permission. Scan a code opens Google's code scanner from Google Play services (`play-services-code-scanner`), which runs the camera in its own activity and returns only the scanned text to the app.

### Permissions

| Permission | Why the app asks for it |
| --- | --- |
| `INTERNET` | The relay at https://app.buccanet.com, which orders and stores the sealed messages |
| `POST_NOTIFICATIONS` | Join requests and new messages, while the app runs and when a push wakes it. Android 13 and later ask the person once, after the device is created |
| `com.google.android.c2dm.permission.RECEIVE`, `WAKE_LOCK` | Added by Firebase Cloud Messaging, which delivers the empty push that wakes the closed app, never shown to the person |
| `ACCESS_NETWORK_STATE` | Added by Google Play services' ML Kit for the code scanner's logs, never shown to the person |
| `chat.buccanet.android.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` | Added by AndroidX for the app's own receivers, signature level, never shown to the person |

### Advertising ID

No. The app does not use the advertising ID, and its merged manifest has no `AD_ID` permission.

### Foreground service

None. The app runs no foreground service.

### Government apps, financial features, health, news

Not a government app. No financial feature. No health feature. Not a news app.
