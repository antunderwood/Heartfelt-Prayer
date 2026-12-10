# Heartfelt Android

Gradle multi-project (`android/settings.gradle.kts`):

| Module | Kind | What it is |
| --- | --- | --- |
| `crypto` | plain JVM | Kotlin port of the decrypt side of `src/lib/crypto.ts` (ADR 0001). Tested against web-generated vectors. |
| `engine` | plain JVM, no Android types | Spoken session engine: cached ciphertext + settings + injected decryptor in, speech items and pauses out. |
| `app` | Android application | Capacitor shell loading the live site (ADR 0002). Included only when an Android SDK is found (`ANDROID_HOME`, or `sdk.dir` in `android/local.properties`). Not built in CI yet. |

```
cd android
./gradlew test                           # crypto vectors + engine tests, no SDK needed
node tools/gen-vectors.mjs               # regenerate crypto/src/test/resources/vectors.json (synthetic data; needs network for npx esbuild)
```

## Phone shell

`app` is a Capacitor WebView (`com.capacitorjs:core` from Maven, no node toolchain) loading `server.url` from
`app/src/main/assets/capacitor.config.json`. Web deploys reach the app with no rebuild; auth stays same-origin.

```
cd android
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk   # phone with USB debugging on
adb shell am start -n app.heartfelt/.MainActivity
```

CI (`.github/workflows/android.yml`) runs `gradle test` on every push and pull request touching `android/`.

## Android Auto

`HeartfeltMediaService` (`app`) is a `MediaBrowserServiceCompat` that Android Auto lists as a media app. It works with the phone
app closed and offline: the Account key comes from the Keystore (`KeyVault`), the ciphertext cache from `CacheStore`, and each
prayer is decrypted only as it is spoken, then read by the on-device TTS voice (`TtsSpeaker`).

Tested on a plain JVM (`engine`): `BrowseTree` (Pray-page groupings, messages when not signed in or empty), `SessionPlayer`
(speak, pause, next/previous, manual vs timed pacing), `DeviceSettings`, `FocusPolicy` (calls and navigation pause then resume),
`MusicPolicy` (ducking, track advance). The Android glue (`HeartfeltMediaService`, `TtsSpeaker`, `MusicPlayer`, plugins) is thin.

Music tracks are the web app's own `static/music/*.m4a`, copied into the APK assets at build time.

The phone UI mirrors per-device settings (pacing, titles only, music on/shuffle/track) to the `HeartfeltSettings` plugin
(`src/lib/devicesettings.ts`); the service reads them when a session starts.

Try it in the Desktop Head Unit:

```
cd android && ./gradlew :app:installDebug
# phone: Android Auto > developer settings > Start head unit server (enable Unknown sources for sideloaded builds)
adb forward tcp:5277 tcp:5277
$ANDROID_HOME/extras/google/auto/desktop-head-unit
```

Open Heartfelt on the phone once, signed in and online, so the key and cache are in place. Then pick Heartfelt in the car's media apps.

## Crypto

Proves ADR 0001: `HeartfeltCrypto.kt` uses only `HmacSHA256` and `AES/GCM/NoPadding` from `javax.crypto`
(PBKDF2 and HKDF are hand-rolled on HMAC, because provider-level PBKDF2 has varied in password encoding across Android versions).
Covered: password path (600k and 1k iterations, unicode), recovery phrase path, account key unwrap, per-prayer DEK unwrap and
content decrypt (unicode, empty body, null note, ~24 KB body), tag and set names, tamper and wrong-key rejection.
Not covered (needs a device): Android Keystore wrapping, Android's own javax.crypto provider, 600k-iteration timing on a phone.
Regenerate vectors and re-run whenever `crypto.ts` changes its scheme.

## Engine

`SpokenSessionEngine(decryptor, random).open(cache, source, settings)` returns a `SpokenSession` cursor. `next()` and
`previous()` each return one unit (a prayer or a reading) as `Speak` items followed by a `Pause` (Timed pacing, none after the
last unit) or `AwaitAdvance` (Manual pacing). Decryption happens lazily per unit; a record that fails to decrypt becomes a spoken
notice and the session continues. Sources: All, set, tag, Today's reading. Settings: pacing, titles only, shuffle.
