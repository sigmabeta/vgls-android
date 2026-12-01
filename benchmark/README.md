# `:benchmark`

> The on-device benchmark module: VGLS's Scenarios, run by SAGE's perfbench driver against the benchmark build.

A `com.android.test` module that instruments `:apps:android`'s `benchmark` build type from outside. It holds
only what is VGLS's: the app description, the Scenarios (`VglsScenarios`), and the test classes that hand them to
SAGE's `DeviceBench`. Gestures, settling, measuring and result writing are SAGE's
(`sage/testing/perfbench-device/README.md`). The benchmark app, its restore and reset broadcasts and the Fixture are
described in `docs/benchmark-app.md`.

## Module facts

- **Plugin:** `com.android.test`; **Target:** Android only; **Source set:** `src/main/java`.
- **Dependencies:** SAGE's `perfbench-device` (exports the macrobenchmark, UiAutomator and runner libraries),
  `:vgls:common:nav:api` (the deep-link scheme), `:vgls:common:fixture:api` and `:real` (the Fixture's constants and
  the catalog Scenario targets come from).
- **Run:** `./gradlew :benchmark:connectedBenchmarkAndroidTest` on a physical device.
