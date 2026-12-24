# Ba2Plus for Android

A financial calculator that works like a BA II Plus, with guided lessons, built with Jetpack Compose.
It works offline and asks for no permissions.

- `core/`: the calculator and the lessons, in plain Kotlin
- `app/`: the interface, vibration and saved settings

## Build

Needs JDK 17 or newer and the Android SDK (platform 36). Android Studio provides both.

    ./gradlew test                  # calculator and interface tests
    ./gradlew :app:assembleRelease  # app/build/outputs/apk/release/app-release.apk

The release build is signed with your local debug key so it installs directly. Android only updates
an app in place when the key matches, so set up your own signing key before sharing it.

## Differences from the device

- P/Y starts at 12, as in the manual these lessons follow. Newer devices start at 1; change it with 2ND P/Y.
- The French depreciation methods (SLF and DBF) are left out.

Not affiliated with or endorsed by Texas Instruments.
