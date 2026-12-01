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
3. **Rewrites user content in place** (`UserContentResetter`, `:vgls:common:fixture:reset:real`). The pristine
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

## Measuring list scrolling on a phone

`./scripts/benchmark/device-ui.sh` measures the `ui` axis on every attached phone and compares each with its own
Baseline. The `:benchmark` module (`com.android.test`, self-instrumenting, matches the app's `benchmark` build type)
holds only what is VGLeadSheets': the app under test and each Scenario's recipe (`VglsScenarios`), and a test class that
hands them to SAGE's `DeviceBench`. Launching, settling, strokes, position checks, measuring and writing the result
are SAGE's `perfbench-device`; the Baseline flow is SAGE's `device-common.sh`. The test APK is non-debuggable, like the
app: a debuggable APK runs the harness's own Kotlin several times slower.

```sh
scripts/benchmark/device-ui.sh                              # first run records a Baseline, later runs compare
scripts/benchmark/device-ui.sh --record                     # median of 3 passes becomes the Baseline
scripts/benchmark/device-ui.sh --scenario ui.home_scroll    # one Scenario (also ui.games_scroll, ui.songs_scroll,
                                                            # ui.composers_scroll, ui.game_detail_scroll); never records or compares
scripts/benchmark/device-ui.sh --iterations 5 --threshold 0.95
./verify.sh --device-ui                                     # opt-in in the full suite; "no device" (exit 3) is SKIP, not FAIL
```

Defaults: 5 iterations, threshold 0.95, median of 3 for `--record`. Baselines live under
`build/perfbench-baseline/device` (never committed); `VGLS_PERF_BASELINE` points elsewhere.
CI compiles `:benchmark` (`:benchmark:compileBenchmarkKotlin`) and lints it; it neither assembles the minified APK nor
runs on a device.

### `ui.home_scroll`

- **Start**: the launcher intent, so what is measured is Home itself. Ready when one of Home's section titles shows.
  A title shows while its content still loads, so the settle wait (the list's position, which changes as sections land,
  must hold still for 1 s) is what waits for Home to finish.
- **Gesture**: SAGE's no-fling `cycle` on the vertical list: two strokes toward the end, then back past the top; the
  texts and offsets must be identical at the end of every cycle, or the Scenario fails. Three cycles per iteration.
- **Sections**: `GridImage`, `CrossfadeImage` (SAGE's image composables) and `VGLS.PdfThumbnail`, `VGLS.CrossfadeSheet`,
  `VGLS.PdfRenderPage` (the app's). A section that recorded nothing is left out of the result, so check on a
  device that all five are present with non-zero sums.
- **Seed** (once per Scenario, after the compilation reset, unmeasured): restore broadcast with `-f 32`
  (`FLAG_INCLUDE_STOPPED_PACKAGES`, because a fresh install is a stopped package) and require `FIXTURE_READY`; force-stop;
  one unmeasured pass of the Scenario so the images and sheets it shows are on disk. There is **no warm-up cycle per
  iteration** (`warmUpCycles = 0`).
- **Before every iteration**: the reset broadcast above, which must answer `RESET_READY`; `RESET_FAILED` or no answer
  fails the Scenario. After a reset the task is gone, so each launch is a fresh Activity in a warm process.
- **Result**: carries the Fixture hash, read from the restore's `FIXTURE_READY` line (the app that is measured), never
  recomputed. The broadcast parsing is host-tested in `:vgls:common:fixture:api` (`BenchmarkBroadcast`).

### Games, songs, composers and game detail

`ui.games_scroll`, `ui.songs_scroll`, `ui.composers_scroll` and `ui.game_detail_scroll` use the same protocol as Home
(`uiSpec`: seed pass, reset before each iteration, no warm-up cycle, `cycle(VERTICAL, 3, pages = 2)` with the exact
return check). They run after Home, in that order; each can be run alone with `--scenario`, and one failing does not
change the others' ids or order.

| Scenario | Deep link | Ready when | Trace sections |
| --- | --- | --- | --- |
| `ui.games_scroll` | `games` | "Browse by Game" | all five |
| `ui.songs_scroll` | `songs` | "Browse All Sheets" | all five |
| `ui.composers_scroll` | `composers` | "Browse by Composer" | all five |
| `ui.game_detail_scroll` | `games/<id>` | "Composers on VGLS" or "Sheets on VGLS" | all five |

- Every one is launched by Deep link to the benchmark package (SAGE's `StartPoint.DeepLink` names the package
  explicitly).
- `<id>` is the Fixture game with the most songs (`ScrollTargets.gameWithMostSongs`, host-tested to have at least 12
  songs; the lists' catalog sizes are host-tested too). It is derived from the generator at test time, not copied.
- Titles can sit in the top bar and show while a list still loads; the settle wait on the list position does the
  "lands last" work. Game detail's section headers appear only once their data has loaded.
- A Deep link to a pushed screen clears the task and puts Home beneath it, so Home's loads also run during the
  landing. The seed pass has warmed them and the settle wait covers them, but Home work can in principle bleed into
  a measured frame; Home draws nothing while covered. If a phone run shows noise only on these Scenarios, look there first.
- Every one asks for all five sections, so each result carries the image, sheet-thumbnail and PDF sections; a
  section a screen never composes is left out of its result. Whether `pages = 2` reaches new rows on each screen, and
  that the sections that should appear are non-zero, needs a phone.

### `ui.sheet_paging`

- **Start**: the Deep link `songs/viewer/<id>/0` (sent to the benchmark package explicitly), for the lowest-id Fixture
  song with six pages (the maximum; chosen by `firstSongWithPageCount` in `:vgls:common:fixture:api`, host-tested in `:vgls:common:fixture:real`). The
  seed refuses to run if the app restored a different Fixture than the one the test generates, since the id would be
  wrong.
- **Ready**: page 1's content description (`<title> from <game>, page 1`; every pager page carries one, and it is the only
  text the viewer shows once its controls hide), then the controls have hidden. The chrome hides about 1.5 s after the
  screen opens and the page buttons 1 s after that; nothing in the accessibility tree says so, so `ViewerControlsGate`
  waits until the system bars have been out of the tree for 1.5 s, or 4 s after the wait began if they never read as
  hidden. Measuring starts after that.
- **Gesture**: five no-fling strokes of 0.9 (of the 80% of the screen width left by the gesture margins, so 72% of a
  page: past the pager's half-page snap point with no fling velocity, short of two pages) toward the end, then five back.
  After **every** stroke the page the description names must be the expected one; a stroke that snapped back, or moved
  two pages, fails the Scenario. At the end of each cycle the position must equal the start exactly. Three cycles.
- **Sections**: `VGLS.PdfRenderPage`, `VGLS.PdfRenderRegion` and `VGLS.CrossfadeSheet`. Reset clears the in-memory
  image cache before every iteration, so rendering occurs inside the measured window.
- **The 10 s play record** (the viewer saves a play after ten seconds): it is a database write, undone by the reset
  before the next iteration (and the viewer's timer is not running at the start of an iteration, since the reset kills
  its activity).
- **Immersive**: the seed runs `settings put secure immersive_mode_confirmations confirmed`, so Android's one-time
  "Viewing full screen" overlay does not cover the first viewer launch and take UiAutomator's focus. This is a
  device setting that stays after the run; the key is the same before and after API 30.

Scenario ids for both axes live in `VglsScenarios`; the startup axis has its own test class (below).

## Measuring cold and warm launch

`./scripts/benchmark/device-startup.sh` measures the `startup` axis: Time to first content, cold and warm. It is its own
test class (`StartupBenchmark`), wrapper and verify task, and shares nothing with the `ui` axis, so either runs and
fails without the other (a failed axis keeps its own failure artifacts and does not touch the other's result file).

```sh
scripts/benchmark/device-startup.sh                          # first run records a Baseline, later runs compare
scripts/benchmark/device-startup.sh --scenario startup.cold  # one Scenario (or startup.warm); never records or compares
./verify.sh --device-startup                                  # opt-in; "no device" (exit 3) is SKIP, not FAIL
```

### What "first content" is, and who reports it

The benchmark build reports the Activity fully drawn (`Activity.reportFullyDrawn()`) when Home composes its first
image-bearing row, whether or not the image has loaded; the macrobenchmark's `StartupTimingMetric` records that as
`timeToFullDisplayMs`, and that is the Scenario's Time to first content.

- SAGE's `CrossfadeImage` and the app's `CrossfadeSheet` and `PdfThumbnail` ask for the report through SAGE's
  `LocalFirstContentReporter` the first time they compose (`ReportFirstContent`). Loading skeleton rows
  (`LoadingItem`, `LoadingTextItem`) use none of them, so a skeleton is not content.
- `RemasteredActivity` provides the local from `ActivityGraph.firstContentReporterFactory`, which keeps the activity
  module the same in every build type. The app module binds it per variant: `src/benchmark/.../FirstContentModule`
  returns a reporter that calls `reportFullyDrawn()` through `OnceReporter` (host-tested in `:vgls:common:fixture:real`:
  once per Activity however many rows compose, again for a recreated Activity), and the `src/nonBenchmark` twin returns
  null. In debug and release the local stays null: a null check per image, no `OnceReporter` class, no report.
  Desktop never provides it.

### Scenarios

| Scenario | Launch | Per iteration |
| --- | --- | --- |
| `startup.cold` | launcher intent, process killed and page cache dropped first (by the library) | nothing |
| `startup.warm` | launcher intent, process alive, new Activity | reset broadcast (clears Coil's memory cache, finishes the old Activity) |

- **Seed** (once per Scenario, after the compilation reset, unmeasured): restore broadcast, require `FIXTURE_READY`,
  force-stop, then one launch that waits for Home's content, so databases, images and sheets exist as files. For cold,
  the library then kills the process and drops the page cache, so the measured launch starts cold.
- **Why cold has no reset**: a cold start kills the process *before* the setup block, and a reset broadcast would start
  it again. Startup launches write no user content, so nothing needs resetting. Warm keeps the process, so without the
  reset Coil's memory cache would hand Home's images to the next iteration; with it every warm iteration starts from the
  same image memory state.
- **Content wait**: the measured block holds the trace open until a game cover is on screen (accessibility description
  ending in one of `FixtureConstants.GAME_NAME_SUFFIXES`), so the report lands inside the window even when the first
  frame is blank. It only holds the trace; the time is the app's own report. A section title is not content.
- The launcher intent must resolve for `com.vgleadsheets.benchmark`: `RemasteredActivity` has the MAIN/LAUNCHER filter in
  the library manifest, merged into the benchmark build.
- **Result**: carries the Fixture hash (from the restore's `FIXTURE_READY` line).

### Gotchas

- **Wireless adb**: a phone attached over two transports (mDNS and IP) is run twice and collides, so the script skips it
  with a flag. Use one transport per phone.
- **Immersive confirmation**: Android's first-time "viewing full screen" prompt can cover a touch when a screen goes
  immersive. Home does not trigger it; the viewer does, and the seed pre-confirms it (see `ui.sheet_paging`).
- `adb uninstall com.vgleadsheets.benchmark` and `com.vgleadsheets.benchmark.macro` remove both packages.

## Modules

The Fixture is split by layer, each with a README:

| Module | Holds |
|---|---|
| `:vgls:common:fixture:api` | Constants, catalog value types, request resolver, broadcast parsing, Scenario target helpers |
| `:vgls:common:fixture:real` | Generator, sheet PDFs and images, the hash, the restorer, `OnceReporter` |
| `:vgls:common:fixture:database:real` | Room writer, manifest and file writer, the generator Gradle tasks and their consumable configurations |
| `:vgls:common:fixture:fake` | `FixtureVglsApi`, the benchmark variant's API stand-in |
| `:vgls:common:fixture:reset:real` | `UserContentResetter` |
| `:benchmark` | The Scenarios and test classes |

Only the app's `benchmark` variant depends on them; debug and release contain no fixture class or asset.
