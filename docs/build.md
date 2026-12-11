# Build from source

A modern, fully multiplatform Kotlin stack.

- **Kotlin Multiplatform**: shared code across Android and desktop (JVM)
- **Compose Multiplatform**: one UI for both targets
- **Metro**: compile-time dependency injection
- **Voyager**: navigation
- **Room**: the on-device catalog database
- **Kotlin Coroutines**: async work and sheet downloads

## Prerequisites

You need JDK 17 or newer and the Android SDK, with `sdk.dir` set in `local.properties`.

Clone with the `sage` submodule:

```sh
git clone --recurse-submodules https://github.com/sigmabeta/vgls-android.git
cd vgls-android
```

Already cloned without submodules? Initialize it first:

```sh
git submodule update --init --recursive
```

## Android

Assemble a debug APK:

```sh
./gradlew :apps:android:assembleDebug
```

Or install a debug build on a connected device:

```sh
./gradlew :apps:android:installDebug
```

Builds without a `google-services.json` leave out Firebase and work without one.

## Desktop

Run the desktop app (Compose Multiplatform, JVM):

```sh
./gradlew :apps:jvm:run
```

## Checks

`scripts/ci/verify.sh` runs the same checks CI does (ktlint, detekt, Paparazzi screenshot tests, the
desktop build, Android lint and a debug APK) and prints a pass/fail summary.

```sh
scripts/ci/verify.sh
```
