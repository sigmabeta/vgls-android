# `:vgls:common:uitest`

> UI specs that drive the real VGLS shell over a Metro test graph, on the desktop JVM and on a device.

A test-only module: it has no main source. It hosts `RemasterAppUi`, the shell both apps show, through
SAGE's `:testing:uitest-harness` (`runSageUiTest`, `SageUiTest`). The specs live in `src/jvmTest/kotlin`,
and SAGE's `sage.compose.uitest` plugin mirrors them onto `androidDeviceTest`, so the same scripts run
in both places.

## Contents

- `VglsUiTest.kt`: `runVglsUiTest { … }` and the VGLS verbs (`clickWhenShown`, `clickBrowseLink`,
  `clickContentDescription`, `assertExistsWhenShown`). The catalogue arrives off the Compose clock, so
  the verbs that act on or assert loaded content wait for it first (10 s at most). When the test ends,
  the ViewModels are cleared and the graph's app scope is cancelled.
- `harness/TestAppGraph.kt`: the Metro graph. It holds what the apps' graphs hold, with fakes where
  those would leave the test: `FakeVglsApi` over the seeded `FakeModelGenerator` (the apps' seed, so
  the catalogue has the names the specs use), fake sheet downloads, SAGE's `FakeStorage`, an
  always-online network and an image loader that draws a flat colour (`harness/FakeImageLoader.kt`).
  One graph per test.
- `src/jvmTest/desktop` (desktop only, not mirrored): in-memory databases on the bundled SQLite driver,
  and Coil's desktop platform context.
- `src/androidDeviceTest` (device only): the instrumentation's target `Context`, and in-memory
  databases in place of `AndroidDatabaseModule`'s on-disk ones.
- The specs: one per screen reached from Home (`SmokeTest`, `BrowseScreenTest`, `SearchScreenTest`,
  `MenuScreenTest`, the list and detail screens, Favorites and the offline screens).

## Running it

```sh
./gradlew :vgls:common:uitest:jvmTest                      # desktop; also part of hostTest
./gradlew :vgls:common:uitest:assembleAndroidDeviceTest    # builds the device test APK
./gradlew :vgls:common:uitest:connectedAndroidDeviceTest   # on a device; -Psage.uitest.actionDelayMs=1500 to watch
```

On the desktop, a failed spec leaves a screenshot and a semantics dump in `build/uitest-failures`.
The desktop run is capped at 15 minutes, so a spec that never settles fails instead of hanging.
