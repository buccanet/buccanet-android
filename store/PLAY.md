# Buccanet on Google Play

Buccanet for Android (package `chat.buccanet.android`, app ID 4972799397757100590 in the Play Console of developer account 6542208391737425221, EMMANUEL MANAGEMENT SAS) reaches Google Play through three scripts of this folder. The texts of the listing are in `store/listing.json`, and every file the scripts make goes to `store/build/play`, which git ignores, screenshots included. Run `npm install` in `store/` once.

1. `npm run pack` builds the core of `vendor/buccanet` (`build-core.sh`), then the release bundle signed with the upload key of `~/.config/buccanet-android/.env`, copied to `store/build/play/buccanet-<version>.aab`. R8 shrinks and obfuscates the release build (`app/build.gradle.kts`, `app/proguard-rules.pro`), and its mapping goes beside the bundle as `buccanet-<version>-mapping.txt`. The release build talks to the production relay, https://app.buccanet.com.
2. `ANDROID_SERIAL=<emulator> npm run render` takes the screens from the app on that emulator (see below), then draws the 512 pixel icon from the core's master icon, the 1024 by 500 feature graphic and five phone screenshots of 1080 by 1920 from `store/play.html`. `npm run render -- --frames-only` draws the images again from the screens already in `store/build/play/captures`.
3. `npm run upload -- --dry-run` checks the texts, the bundle, its mapping and the images against Play's limits without calling Google. `npm run upload` then opens an edit, sends the bundle (or reuses the one Play already holds with the same bytes), sends the mapping as the deobfuscation file of the bundle's version code, puts the bundle on the internal testing track with the version's release notes, writes the listing's texts, contact email and website, replaces the icon, the feature graphic and the screenshots, and commits the edit. `-- --draft` leaves the release as a draft.

The Gradle runs need a JDK 21 in `JAVA_HOME` and the Android SDK in `ANDROID_HOME`, for example `JAVA_HOME=/opt/homebrew/opt/openjdk@21 ANDROID_HOME=/opt/homebrew/share/android-commandlinetools`.

## The upload key

`~/.config/buccanet-android/upload.jks` holds the upload key, alias `buccanet-upload`, RSA 4096, valid until 6 December 2056, owner `CN=Buccanet, O=EMMANUEL MANAGEMENT SAS, C=FR`. Its certificate SHA-256 is `01:50:DA:52:53:8A:60:04:E4:5A:B0:77:53:A6:8E:B1:DC:AD:D7:79:4F:69:48:F4:7C:2A:8E:6D:F9:D7:DB:2E`. `~/.config/buccanet-android/.env` holds `BUCCANET_UPLOAD_KEYSTORE`, `BUCCANET_UPLOAD_KEYSTORE_PASSWORD`, `BUCCANET_UPLOAD_KEY_ALIAS` and `BUCCANET_UPLOAD_KEY_PASSWORD`. Both files have mode 600, and `~/.secrets/mac/ilan/` holds a sealed copy of each (`Users__ilan__.config__buccanet-android__upload.jks.sops.json` and `Users__ilan__.config__buccanet-android__.env.sops.json`). A Gradle run without these variables builds an unsigned release, which Play refuses.

## Native libraries

The bundle carries the core (`libbuccanet_ffi.so`), JNA's `libjnidispatch.so` and Compose's `libandroidx.graphics.path.so`, for arm64 alone: `build-core.sh` builds the core for `arm64-v8a`, and `abiFilters` keeps JNA's other architectures out, so Play offers the app to arm64 phones. Each library is aligned on 16 KB pages. The core's release profile strips its symbols (`strip = true` in `vendor/buccanet/Cargo.toml`), so the bundle carries no native debug symbols and Play's notice about them stays.

## The emulator for the screens

The screens come from the `storeScreens` build: the release build, shrunk by R8 the same way, pointed at a local relay and signed with the debug key. `StoreScreensTest` (`app/src/androidTest`) runs it in three phases, and `store/cast.mjs` plays Jonah, Priya and their agent Scout between them, each a `bucca` profile driven through `bucca mcp`. The phone creates the device of Maya, adds Priya and Jonah by their friend names, then opens Release night, answers, and waits for Scout's step. The relay runs on port 8766 (`BUCCANET_STORE_RELAY_PORT` names another) on a fresh MongoDB database that the script drops at the end. `buccanet-relay` and `bucca` come from `../.cargo-target/release` (`BUCCANET_BIN` names another folder), and MongoDB listens on 127.0.0.1:27017. The status bar shows 10:00 in the system's demo mode. Create a headless emulator of its own, so no other device is touched:

```sh
avdmanager create avd -n buccanet-play-36 -k "system-images;android-36;google_apis_playstore;arm64-v8a" -d pixel_9
# set hw.keyboard=yes in ~/.android/avd/buccanet-play-36.avd/config.ini, so no soft keyboard covers the screens
$ANDROID_HOME/emulator/emulator -avd buccanet-play-36 -port 5596 -no-window -gpu swiftshader_indirect -no-audio -no-snapshot &
ANDROID_SERIAL=emulator-5596 npm run render
adb -s emulator-5596 emu kill && avdmanager delete avd -n buccanet-play-36
```

## In the Play Console

The API creates neither the app nor its first release. These steps are taken once.

1. **The app.** Done on 6 December 2026: Buccanet, default language English (United States), App, Free, with the Developer Program Policies and the US export laws declarations accepted. The developer account is EMMANUEL MANAGEMENT SAS, an organisation, so Google asks for no closed test of 12 testers.
2. **The service account.** Done on 6 December 2026: `play-release@tensorpass-plan.iam.gserviceaccount.com`, whose key is `~/.config/google-play/service-account.json`, has the permissions Release apps to testing tracks, Manage testing tracks and edit tester lists, and Manage store presence on Buccanet. Until the first bundle is in, the API answers 403 to a new edit.
3. **The first bundle and Play App Signing.** In Test and release, Testing, Internal testing, create a release and upload `store/build/play/buccanet-0.1.0.aab` from `npm run pack`. Play takes the bundle's package name for good and offers Play App Signing with a key Google generates: accept it. The upload key is the one above. Save the release as a draft: `npm run upload -- --draft` fills it and reuses this bundle.
4. **The App Links certificate.** In Test and release, App integrity, App signing, copy the SHA-256 of the app signing key. The `assetlinks.json` of https://app.buccanet.com needs it beside the upload key's, so Android verifies the links to `/contact`, `/link/` and `/join/` that the manifest declares with `autoVerify`.
5. **The testers.** In Internal testing, Testers, add a list with the owner's Google account, then open the release's opt in link on the phone.
6. **The store settings.** In Store presence, Store settings, set the category to Communication. The contact email and the website come from `npm run upload`.
7. **App content.** Answer each declaration of Policy and programs, App content, as the sections below give them.
8. **The release.** Run `npm run upload -- --draft`, then roll the internal release out in the Console. Later releases go up with `npm run upload`, which rolls them out on the internal track at once. Each later bundle needs a higher `versionCode` in `app/build.gradle.kts`.

Three parts outside this repository need work before the app leaves internal testing:

1. **The privacy policy.** https://buccanet.com/privacy covers the public relay, the web app and the site. It needs a section on the Android app: the keys sealed by the Android Keystore and kept out of backups, notifications only while the app runs, and the code scanner of Google Play services described under Data safety. The policy also says no company stands behind Buccanet, while the developer on Google Play is EMMANUEL MANAGEMENT SAS, so the policy should name who publishes the app.
2. **Reporting.** Google Play's policy on user generated content asks for a way to report objectionable content and users inside the app, beside blocking, which the app has. The core's report feature and its Android screen come in a later pass, before the first production release. A report hands the relay plaintext the person chooses (the reported person's name, the reason, the person's own words and the messages it quotes), which the relay keeps 180 days (`vendor/buccanet/docs/PRIVACY.md` once the core lands it), so the Data safety answers then gain Personal info, Name, and Messages, Other in app messages, each optional and for Fraud prevention, security and compliance.
3. **Deleting this device.** The core's delete this device feature and its Android screen come in the same later pass. The Data safety answer about deletion then names it: the app deletes the device's registration on the relay, its mailbox and its friend names.

## Answers to the declarations

### Privacy policy

https://buccanet.com/privacy

### Ads

No. The app shows no ads.

### App access

All functionality is available without special access. Buccanet has no accounts: the reviewer opens the app, types any name and taps Start chatting, and the phone creates its own keys and registers its device on https://app.buccanet.com. New room, then Invite to this room, makes an invite link; Contacts, Add a friend takes a friend name made by another device.

### Content rating

Category: Social or communication. Every question about violence, fear, sexuality, language, controlled substances, crude humour and gambling: No. Users interact with each other or exchange content: Yes, in rooms and direct chats, end to end encrypted. Users share their location: No. The app sells digital goods: No. The app gives unrestricted access to the internet: No. The app's own features generate content with AI: No. The agents in a room are members that other people run on their own computers, and their messages reach the app as any member's do.

### Target audience

18 and over. Buccanet is a tool for people who run AI agents and talk with them, its privacy policy says it is not directed at children, it asks for no age, and anyone with an invite link or a friend name can reach the person.

### Data safety

The answers come from the code as of 6 December 2026 (core `ed4d34e`). Google does not count as collected the data that is unreadable by anyone other than the sender and the recipients as a result of end to end encryption (https://support.google.com/googleplay/android-developer/answer/10787469). Messages, photos, names in rooms, join requests, invitations, presence, typing and read positions travel sealed with MLS or with keys only the members hold, so they are left out (`vendor/buccanet/docs/PRIVACY.md`).

1. Does the app collect or share any of the required user data types? Yes.
2. Is all of the user data collected by the app encrypted in transit? Yes. The release build reaches the relay over https alone (`res/xml/network_security_config.xml` refuses plain HTTP), and ML Kit sends its logs over https.
3. Account creation: My app does not allow users to create an account. A device registers a signing key with the relay and gives no email address, phone number or password.
4. Data deletion: users can ask for their data to be deleted at hello@buccanet.com. Leaving a room deletes its keys on the device, sealed messages expire after 30 days, and uninstalling the app deletes the device's keys.

The data types, none of them shared:

| Data type | What it is | Where it goes | Required | Purposes | Processed ephemerally |
| --- | --- | --- | --- | --- | --- |
| Device or other IDs | The device's random id and public signing key, which the relay stores to deliver its messages; and the identifiers ML Kit logs | The relay at app.buccanet.com; Google, for ML Kit | Required | App functionality; Analytics (ML Kit) | No |
| Personal info, Name | The name the person chose, inside the card a friend name leaves on the relay for 10 minutes at most. The card is sealed under a key the friend name derives, which a relay could guess (`PRIVACY.md`, Limits), so it is declared | The relay at app.buccanet.com | Optional, only when the person makes a friend name | App functionality | No |
| App info and performance, Diagnostics | The device's model and OS version, the app's package and version, performance metrics and error codes that ML Kit logs for Scan a code (https://developers.google.com/ml-kit/android-data-disclosure) | Google | Required | Analytics | No |

ML Kit's page says it transfers this data to no third party. The app has no analytics or crash reporting of its own.

### Camera

The app declares no camera permission. Scan a code opens Google's code scanner from Google Play services (`play-services-code-scanner`), which runs the camera in its own activity and returns only the scanned text to the app.

### Permissions

| Permission | Why the app asks for it |
| --- | --- |
| `INTERNET` | The relay at https://app.buccanet.com, which orders and stores the sealed messages |
| `POST_NOTIFICATIONS` | Join requests and new messages while the app runs. Android 13 and later ask the person once, after the device is created |
| `ACCESS_NETWORK_STATE` | Added by Google Play services' ML Kit for the code scanner's logs, never shown to the person |
| `chat.buccanet.android.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` | Added by AndroidX for the app's own receivers, signature level, never shown to the person |

### Advertising ID

No. The app does not use the advertising ID, and its merged manifest has no `AD_ID` permission.

### Foreground service

None. The app runs no foreground service.

### Government apps, financial features, health, news

Not a government app. No financial feature. No health feature. Not a news app.
