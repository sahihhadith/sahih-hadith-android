# صحيح الحديث — Sahih Hadith

A native Android reader for authentic hadiths, built for people who read a few a day and tick them off.
Arabic-first, right-to-left, works offline.

Written in Kotlin with the Android SDK. No WebView, no cross-platform wrapper: Activities,
Fragments, RecyclerView and SQLite.

## What it does

- Browse hadiths as numbered cards: matn only, no narrator chain on the card.
- Tap a card for the full matn, the chain (السند) folded away, a plain-Egyptian "المعنى المبسط"
  and the takhrij (التخريج).
- "خلصته" marks a hadith read and moves it to the المقروءة tab, with undo.
- Favourites, search across matn and meaning (diacritic-insensitive), progress with today's count and
  a day-by-day log.
- Night mode (system / light / dark), adjustable matn size, share a hadith as an image.
- Data comes from a versioned API with a checksum, verified before it replaces anything; the previous
  data keeps working if a check fails.

## Build

Requirements: JDK 17, Android SDK with platform 34 and build-tools 34.0.0.

```bash
export JAVA_HOME=/path/to/jdk-17
export ANDROID_SDK_ROOT=/path/to/android-sdk
export ANDROID_HOME=$ANDROID_SDK_ROOT
./gradlew assembleRelease        # uses the bundled Gradle 8.7 wrapper
```

`local.properties` must contain `sdk.dir=/path/to/android-sdk`.

Output: `app/build/outputs/apk/release/`.

Signing: add a `signingConfigs { create("release") { ... } }` block and reference it from the release
build type, or sign afterwards:

```bash
zipalign -p 4 app-release-unsigned.apk aligned.apk
apksigner sign --ks release.jks --ks-key-alias KEY --out app-release.apk aligned.apk
```

## Tests

Robolectric runs the app on the JVM — no device or emulator needed:

```bash
gradle testDebugUnitTest
```

Covers activity startup, seeding, search, the content-update checksum and progress preservation,
and renders screenshots of each screen through `@GraphicsMode(NATIVE)`.

## Data

The hadith dataset is **not** in this repository: it is licensed separately by the project owner.
See [data/README.md](data/README.md) for the API, the checksum contract and the offline behaviour.

### First run with no bundled data

The published build carries no dataset. On a fresh install the app:

1. opens immediately with an empty list and the message "البيانات لسه بتتحمل من النت";
2. offers a "حمّل البيانات" button, and also starts an automatic check four seconds after the first
   screen (throttled to once every six hours, but never throttled while the database is empty);
3. downloads the dataset from the API, verifies the sha256 checksum from the manifest, and stores it;
4. shows the hadiths, then works offline from then on.

If the download fails the app stays usable: it says so and the button can be retried. Nothing is
written unless the checksum matches.

### No self-updater

The app does not download or install its own updates, and does not request the
`REQUEST_INSTALL_PACKAGES` permission that would allow it: F-Droid's inclusion policy forbids
self-updating apps. App updates arrive through F-Droid; only *content* is updated in-app, from the
API, with a checksum.

### F-Droid build

The repository builds as published, with no dataset and no build flags or flavours:

```bash
./gradlew assembleRelease
```

- `applicationId`: `com.sahihhadith.app`
- `versionCode`: `1004`
- `versionName`: `2.0.4`
- no NDK, no native code, no prebuilt binaries
- dependencies are AndroidX and Material only (Apache 2.0)

`./gradlew testDebugUnitTest` passes in this configuration too: the tests that need the bundled
dataset skip themselves with an explanatory message, and a dedicated test covers the empty first run.

## Licence

Copyright (C) 2026 Ziad Khaled.

This program is free software: you can redistribute it and/or modify it under the terms of the GNU
General Public License as published by the Free Software Foundation, either version 3 of the License,
or (at your option) any later version.

This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even
the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU General
Public License for more details: [LICENSE](LICENSE).

Bundled typefaces and icons are under their own licences — see [LICENSES/](LICENSES/).
