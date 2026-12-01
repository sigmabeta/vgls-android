# The benchmark app

`./gradlew :apps:android:assembleBenchmark` builds `com.vgleadsheets.benchmark`: release-shaped (R8, resource
shrinking), debug-signed, profileable, installable beside the real app. It opens on the generated Fixture
(see ADR 0001) and never touches the network. Debug and release contain none of what follows.

## What differs from release

Only the `benchmark` variant has `src/benchmark`; debug and release take the twins in `src/nonBenchmark`.

| Concern | Benchmark | Debug / release |
| --- | --- | --- |
| Data | Fixture databases bundled under `assets/fixture/databases`, restored on request | Whatever the user has |
| Clock | `FixtureConstants.CLOCK_MS` (2026-03-15 12:00 UTC) | System clock |
| Randomness | `SeededRandomProvider(FixtureConstants.SEED)` | `SystemRandomProvider` |
| VGLS API | `FixtureVglsApi`: last updated at the Fixture clock, so nothing is newer; no digest | Real or fake API |
| Covers, photos | `DisabledVgmMetadataApi`: always "not modified" | Real when a URL is configured |
| Sheet downloads | The shipping `SheetDownloadApiImpl` and downloader (download, disk, render, cache) | Real or fake |
| Sheet and image bytes | Every OkHttp client (Ktor engine, Coil, connectivity probe) answers from `assets/fixture/files` through `FixtureAssetInterceptor`; any request the Fixture has no file for fails with an `IOException` naming the URL | Unchanged |
| Network status | Always `ONLINE`, with no probe (the downloader and Coil's fail-fast checks skip fetching otherwise, and there is no network by design) | Tracks the device |
| Manifest | `INTERNET` permission removed; restore receiver added | Unchanged |

The periodic offline-download job is still scheduled, so startup does the same work as release. It cannot reach
the network (no permission, refusing clients) and the Fixture has no offline songs for it to fetch.

## Restoring the Fixture

The receiver `com.vgleadsheets.benchmark.BenchmarkRestoreReceiver` copies the bundled databases into the app's
`databases` directory, then opens each with the same SQLite build the app uses (Requery) and checks
`user_version` against the manifest and `PRAGMA integrity_check`.

```sh
adb shell am broadcast \
  -n com.vgleadsheets.benchmark/com.vgleadsheets.benchmark.BenchmarkRestoreReceiver
```

`am` waits for the ordered broadcast and prints the outcome:

```
Broadcast completed: result=-1, data="FIXTURE_READY hash=<fixture hash> clockMs=... catalogVersion=19 ..."
```

Wait for `data="FIXTURE_READY`; `result=0` with `FIXTURE_FAILED ...` means nothing usable was written. The receiver
requires `android.permission.DUMP`, which the shell holds and apps don't, and it works from a stopped process.

Replacing a database a running process has open is unsafe, so the harness must, every time:

1. broadcast the restore and wait for `FIXTURE_READY`;
2. `adb shell am force-stop com.vgleadsheets.benchmark`;
3. launch the app.

The receiver never builds the app's dependency graph, so a cold process restored this way has nothing open;
the force-stop matters when the app was already running. Restoring replaces user content too (plays, favorites,
searches), which is what makes a run start from known history.

## Adding more Fixture files to the APK

`apps/android/build.gradle.kts` has `benchmarkFixtureAssets`, a map from an assets sub-path to a Gradle
configuration holding the generated files. Adding an entry stages that directory and adds it to the benchmark
variant's assets through the AGP variant API.
