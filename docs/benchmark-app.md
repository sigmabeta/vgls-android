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
| Manifest | `INTERNET` permission removed; restore and reset receivers and an activity-tracking provider added | Unchanged |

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

## Resetting between iterations

`com.vgleadsheets.benchmark.BenchmarkResetReceiver` puts a **running** app back to a known state without
restarting it, so a `ui` Scenario with a warm process can start every measured iteration from the same place.
Run it after the previous iteration and before launching the next; the work is outside the measured window.

```sh
adb shell am broadcast \
  -n com.vgleadsheets.benchmark/com.vgleadsheets.benchmark.BenchmarkResetReceiver
```

`am` waits and prints `result=-1, data="RESET_READY hash=... activitiesGone=true imageMemoryCleared=<n>B|none userContentPasses=1 changedTables=<list>|none"`.
`changedTables` names the user-content tables that differed from the Fixture before the rewrite, so a run that opened a
sheet for more than ten seconds shows `song_history_entry,song_play_count`. `result=0` with `RESET_FAILED ...` means
something did not happen (including an activity still alive after 5 s); do not measure after that. Then `am start` the app as usual.
Like the restore receiver it requires `android.permission.DUMP`. It starts the app's process if there is none
(building the dependency graph), so for cold-start Scenarios use the restore protocol above with a force-stop instead.

What it does, in order:

1. **Finishes the app's tasks and waits until every activity is destroyed** (a lifecycle counter installed by a
   benchmark-only content provider, plus an empty `appTasks`, plus one main-thread hop; at most 5 s, reported as
   `activitiesGone`). The viewer's play is recorded by `ViewerViewModel.startRecordSongHistoryEntryTimerMaybe`: a
   10 s `delay` in a job launched in `viewModelScope`, also cancelled in `onCleared`. `onCleared` runs when the
   activity's `ViewModelStore` is cleared in `onDestroy`, so once the last activity is destroyed no timer can fire. The
   write itself (`SongHistoryRepository.recordSongPlay`) is launched on the repository's own, app-lifetime scope,
   so a play that fired in the instant before the destroy may still be writing when the reset begins; step 3 covers that.
2. **Clears Coil's memory cache** (the singleton the composables use; `imageMemoryCleared` is the size it held, or `none` if
   no activity has run in the process yet). Image and sheet files stay on disk. It is the only cache of decoded
   bitmaps that outlives a screen: the viewer's PDF renderers (`PdfRegionDecoder`, `PdfToBitmap*Renderer`) and the
   list/collage composables (`CrossfadeImage`, `CollageLayout`) hold bitmaps only for as long as they are composed
   (they read Coil's cache, they don't keep their own), so destroying the activities drops them. The receiver does not read
   an `ImageLoader` from the graph: the graph builds a new one per read (a second disk cache on the same directory).
3. **Rewrites user content in place** (`UserContentResetter`, `:vgls:common:fixture:reset`). The pristine
   `user-content-database` is copied from the APK's assets to the cache directory and opened as a second Room database
   (rollback journal, closed and deleted afterwards). Its rows are read into memory, then every table (plays, counts,
   favorites, searches, offline marks, settings, and the AUTOINCREMENT counters) is emptied and refilled with bound values
   in one immediate transaction on the live database; the result is compared with the pristine rows in another transaction
   (repeated, up to three passes, if a late write got in between). Nothing is attached: on Android a plain read outside a
   transaction may run on a different pooled connection than the one the write used. The database file is never
   replaced, so the open Room instance stays valid, and its `Flow`s re-query because the writes fire Room's invalidation
   triggers. The catalog database is not touched.

It deliberately does not restart the process: code, classes and JIT output stay warm across iterations the way they would
in one long session, and a stopped-then-restored database file never has to be reopened under a live process.

## Adding more Fixture files to the APK

`apps/android/build.gradle.kts` has `benchmarkFixtureAssets`, a map from an assets sub-path to a Gradle
configuration holding the generated files. Adding an entry stages that directory and adds it to the benchmark
variant's assets through the AGP variant API.
