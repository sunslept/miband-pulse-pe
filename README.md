<div align="center">

# MiBand Pulse — Privacy Edition

**An Android-only Xiaomi wearable health analytics app. Your health history is encrypted on your device; product analytics and background release checks are removed.**

[简体中文](README.zh-CN.md) · [繁體中文](README.zh-TW.md) · [Source repository](https://github.com/chiehmin/miband-pulse)

</div>

---

## What it does

MiBand Pulse PE connects to your Xiaomi account and syncs supported Mi Fitness health records directly to your Android device. It keeps the original analytics engine and the four main areas:

- **Today** — daily health overview, sleep, heart rate, overnight HRV, SpO₂, stress and breathing rate.
- **Trends** — historical baselines and changes over time.
- **Activity** — workouts, training load and fitness estimates.
- **Settings** — Xiaomi account, sync controls, preferences and local-data management.

The analytics include Recovery, Strain, ACWR, VO₂ Max and Fitness Age. Exact availability depends on the records exposed by the connected wearable and Xiaomi cloud account.

## Privacy and security

- **Encrypted health database:** Android uses SQLCipher for the local SQLite database.
- **Protected database key:** a random 256-bit database passphrase is stored by the SQLite plugin in Android Keystore-backed encrypted preferences.
- **Safe first-run migration:** existing plaintext SQLite data is checked, backed up using AES-256-GCM under a separate Android Keystore key, converted, and verified before the temporary recovery copy is deleted. If conversion fails, the migration attempts to restore the original database.
- **Backups disabled:** the app excludes its database, credentials and SQLCipher secret from Android cloud backup and device transfer. The short-lived migration snapshot is stored in Android's no-backup directory.
- **Credentials protected:** Xiaomi credentials and the stable device identifier are encrypted with AES-256-GCM using Android Keystore.
- **Restricted network transport:** Xiaomi requests use HTTPS and an explicit Xiaomi/Mi host allowlist. Cleartext HTTP is disabled.
- **No product analytics:** the Android bundle replaces the upstream analytics module with no-op functions. Umami Cloud, its Cloudflare Worker fallback and install/daily-active event reporting are not included.
- **No automatic release polling:** the app does not automatically contact GitHub to check for new versions.
- **Full local erasure:** Settings provides a separate action to delete the local health database, migration recovery copy, database secret, Xiaomi credentials and stable device identifier. This does not delete data stored in your Xiaomi account or Xiaomi cloud.

Network access is still required for Xiaomi account sign-in and health-cloud synchronization. Optional weather/heat compensation may request coarse location only when enabled by the user.

## Android-only scope

This Fork is intended to build and run as an Android application. iOS builds, the browser app, self-hosted server, Docker deployment and upstream release/update channels are out of scope.

The Android application ID is `dev.cmwang.mibandpulse.pe`, so it installs separately from the original MiBand Pulse app. It does not replace or upgrade the original package.

## Build from source

Requirements: Node.js 24, Java 21, Android SDK 36 and the Android SDK platform/build tools.

```bash
npm ci
npm run build:mobile
npm run cap:sync:android -w @miband-pulse/mobile
cd packages/mobile/android
./gradlew assembleDebug
```

The debug APK is produced at:

```
packages/mobile/android/app/build/outputs/apk/debug/app-debug.apk
```

### Persistent release signing (optional)

The Actions workflow can also produce a signed Release APK when a persistent Android signing key is configured. Create the key **once**, keep a secure offline backup, and never commit the keystore to Git:

```powershell
keytool -genkeypair -v -keystore miband-pulse-pe-release.jks -alias miband-pulse-pe -keyalg RSA -keysize 2048 -validity 10000
[Convert]::ToBase64String([IO.File]::ReadAllBytes("$PWD\miband-pulse-pe-release.jks")) | Set-Clipboard
```

In the repository's **Settings → Secrets and variables → Actions**, add these four repository secrets:

- `ANDROID_KEYSTORE_BASE64` — the Base64 value copied above.
- `ANDROID_KEYSTORE_PASSWORD` — the keystore password.
- `ANDROID_KEY_ALIAS` — `miband-pulse-pe` (or the alias you selected).
- `ANDROID_KEY_PASSWORD` — the key password.

The workflow only assembles and uploads `miband-pulse-pe-android-release-signed` when those secrets are present. Keep using the **same keystore and alias for every future release**; losing or replacing the key prevents in-place updates over an already installed signed APK. Without the secrets, CI creates only a debug APK for testing, not a stable release package.

The GitHub Actions workflow on `privacy/android` runs the unit tests, builds the Android package, checks that analytics collector markers are absent, seeds a legacy plaintext SQLite fixture in an emulator, launches the app, and checks that the resulting database is not a plaintext SQLite file.

[Android CI runs and build artifacts](https://github.com/sunslept/miband-pulse-pe/actions)

## Attribution and license

This project is a modified Fork of [chiehmin/miband-pulse](https://github.com/chiehmin/miband-pulse).

Original project copyright: **Chieh-Min Wang (chiehmin)**. The upstream project is licensed under **Creative Commons Attribution-NonCommercial-ShareAlike 4.0 International (CC BY-NC-SA 4.0)**. This Fork retains the upstream license and attribution; modifications are also distributed under the same license. Commercial use is not permitted by that license.

See [LICENSE](LICENSE) for the complete license text. This Fork is an independent community modification and is not an official Xiaomi app or an official release of the upstream project.

For metric formulas and upstream technical background, see the [upstream Metrics & Algorithms Wiki](https://github.com/chiehmin/miband-pulse/wiki/Metrics-and-Algorithms).
