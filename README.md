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

## Licence

Copyright (C) 2026 Ziad Khaled.

This program is free software: you can redistribute it and/or modify it under the terms of the GNU
General Public License as published by the Free Software Foundation, either version 3 of the License,
or (at your option) any later version.

This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even
the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU General
Public License for more details: [LICENSE](LICENSE).

Bundled typefaces and icons are under their own licences — see [LICENSES/](LICENSES/).
