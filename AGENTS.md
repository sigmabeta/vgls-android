# AGENTS.md — VGLeadSheets orientation

Orientation for coding agents. Keep this file lean; update it when a load-bearing
fact below stops being true.

**Before doing any work, pull the latest `sage`:** `git -C sage fetch origin main && git -C sage merge --ff-only origin/main`. If it
won't fast-forward (local sage changes or divergence), stop and ask rather than merging or resetting.

## What VGLeadSheets is

The mobile + desktop companion to www.vgleadsheets.com: browse and view sheet
music (PDF lead sheets) for video-game music, tailored for jam sessions. It fetches
the catalog from the live VGLS API, persists it to a Room database, and renders
sheet PDFs on device. Kotlin Multiplatform with Compose Multiplatform UI, targeting
Android (minSdk 26 / compileSdk 37) and desktop JVM (`:apps:jvm`).

## Architecture at a glance (verified 2026-07-03)

- **DI is Metro** (`dev.zacsweers.metro`), not Hilt (removed). App graphs are
  `@DependencyGraph(AppScope::class)`: `VglsAppGraph` in `apps/android`,
  `JvmVglsGraph` in `apps/jvm`. View-models are contributed with
  `@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())` + `@Inject`
  and resolved in Compose via `metroViewModel<VM>()`. `AppScope` lives in the `sage/`
  submodule (`net.sigmabeta.sage.di.AppScope`, referenced by FQCN). A module that
  owns a `@ContributesIntoMap` VM must be a **direct compile dep of the graph module**
  (Metro only aggregates from the compile classpath) — that's why each app depends on
  every feature module (via `:features:all:di` on Android).

- **Navigation is Voyager** (`cafe.adriel.voyager`), not AndroidX Navigation
  (removed). There is no `NavHost`/`NavBackStackEntry`/`SavedStateHandle`. Screens are
  Voyager `Screen`s; `vgls/common/scaffold`'s `VglsScreens.kt` maps a route string
  (`Destination`) to a `Screen` via `screenForRoute`, and `NavViewModel` drives the
  `Navigator` off the `SageEvent` bus. Screen args are passed to assisted VM factories
  as typed values.

- **KMP source sets**: pure Kotlin → `src/commonMain/kotlin/`. Code that needs `java.*`
  (or is otherwise JVM-bound) → `src/main/java/`, which SAGE's KMP plugin maps to the
  `jvmSharedMain` intermediate source set that both `androidMain` and `jvmMain` depend
  on. Platform-only code → `src/androidMain` / `src/jvmMain` via `expect`/`actual`.
  **Rule: if code CAN be in `commonMain`, it MUST** — verify with
  `compileCommonMainKotlinMetadata`. Converting a module to KMP needs no file moves;
  hoist to `commonMain` incrementally.

- **Module layout** — `<root>:<platform>:<domain>:<layer>`:
  - roots: `:apps:{android,jvm}` (the two entry points), `:vgls:common:*` (the shared KMP
    library modules), `:vgls:android:*` (Android-only libraries), `:features:*` (one per screen).
  - layers: `:api` (interfaces/models/route types, KMP), `:real` (production impl),
    `:fake` (test/alt doubles + desktop stubs), `:di` (Metro `@Provides` wiring —
    `sage.jvm`/`sage.android` + `sage.di`, or `sage.kmp` + `metro` when the wiring must
    aggregate into both graphs). Impls in `:real` are plain classes (no Metro plugin);
    the `:di` module `@Provides` them.
  - Paparazzi screenshot tests live in `:vgls:android:ui:previews:real`, not per
    feature.
  - UI specs (the real shell over a Metro test graph with a fake API) live in
    `:vgls:common:uitest`; they run on desktop (`jvmTest`, part of `hostTest`) and on a
    device from the same files. See its README.

- **List rows render through SAGE's `:common:ui:composables`**; VGLS's own rows/images are
  registered in `VglsRenderers` (`vgls/common/ui/components/api`, installed with `ProvideVglsRenderers`).

- **The `sage/` submodule** provides the base infrastructure every module builds on:
  `AppScope`/DI, coroutines (`SageDispatchers`), logging (`Hatchet`), base UI
  components/strings/icons, the analytics/connectivity/storage/perf/appinfo/time
  interfaces, and the convention Gradle plugins (`sage.kmp`/`sage.android`/`sage.jvm`/
  `sage.di`/`sage.compose.*`). It's referenced by FQCN under `net.sigmabeta.sage.*`.
  It's a git submodule with its own build and version catalog — treat changes to it as
  needing explicit sign-off, and re-run `compileCommonMainKotlinMetadata` after a bump.

## Build / verify (no device, no emulator boot)

```sh
./gradlew :apps:android:assembleDebug   # Android build
./gradlew :apps:jvm:run                 # desktop window (Compose Multiplatform)
./gradlew detekt                        # static analysis
./gradlew ktlintCheck                   # lint (ktlint via the Gradle plugin; reports per module)
./gradlew ktlintFormat                  # auto-fix ktlint findings
./gradlew :vgls:android:ui:previews:real:verifyPaparazziDebug   # screenshot tests
scripts/ci/verify.sh                    # the full CI-mirroring suite (see below)
```

- **`scripts/ci/verify.sh`** runs the same tasks CI does (ktlint, detekt, Paparazzi, a JVM
  shared build, android-lint, debug APK, the download-page script test), independently (one failure
  doesn't stop the rest), and collates logs/reports/APK under `build/verification/` with a pass/fail
  summary. Run it before any `git push`, and only push if it reports `OVERALL: PASS`.
  `scripts/ci/verify.sh --list` / `--skip-apps` / `--rerun` / `<task-name>…` scope it.
- **Releasing** follows SAGE's one process ([`sage/docs/releasing.md`](sage/docs/releasing.md)):
  `main` is the only development branch, and **Cut a release** (`.github/workflows/cut-release.yml`)
  makes the squash-only `release` commit and tags it `X.Y.Z`, which starts **Release**. Release
  builds the desktop installers (deb/rpm/msi/dmg) and the upload-signed APK
  (`.github/workflows/build-dist.yml`), publishes them as the GitHub release, uploads the bundle to
  the Play **beta** track and stops; **Promote to production** (`promote.yml`) moves that same
  bundle to production. **Nightly** (`nightly.yml`) builds `main` every night as the rolling
  `nightly` prerelease, with a `.nightly` application id and the `vgleadsheets-nightly` desktop
  package. Local `createDistributable` / `packageDmg` with
  `-Pvgls.jvm.jpackageJdk=<JDK with jpackage>` if the Gradle JDK lacks it; a release or nightly
  build without `UPLOAD_KEY`/`UPLOAD_KEYPASS` fails its signing check.
- Both **detekt and ktlint** gate commit/push — run both (verify.sh does).
- Kotlin and Android lint warnings, and Gradle deprecations, fail the build
  (`warningsAsErrors` and `org.gradle.warning.mode=fail` in `gradle.properties`). Fix the cause;
  don't suppress it.
- When touching shared code, also compile the JVM target, not just Android:
  `assembleDebug` does **not** build the JVM/desktop target, so an android-only leak in
  `commonMain` slips through. Use `:apps:jvm:classes` (or the module's
  `compileKotlinJvm` / `compileCommonMainKotlinMetadata`).
- Paparazzi: `verifyPaparazziDebug` *checks* the goldens; `recordPaparazziDebug` overwrites
  them (git-LFS). **Presenting screenshots to the user for review:** run `scripts/dev/paparazzi-diff.sh` and
  follow "Presenting screenshots for review" in
  [`sage/CODING_STANDARDS.md`](sage/CODING_STANDARDS.md#presenting-screenshots-for-review). Only
  re-record when the change is intentional and reviewed.
- Device performance benchmarks (`scripts/benchmark/device-ui.sh`, `device-startup.sh`) and the
  offline benchmark build are described in [`docs/benchmark-app.md`](docs/benchmark-app.md).
- Don't boot an AVD to verify — stop after build + lint and hand device testing to the
  user. Don't `git commit` / `git push` unless explicitly asked.

## Never push without (hard gate)

`git push` is forbidden unless **all three** hold — no exceptions, no "it's a tiny change":

1. **`scripts/ci/verify.sh` passes** (`OVERALL: PASS`) — the full CI-mirroring suite (ktlint, detekt,
   Paparazzi, JVM shared build, android-lint, debug APK).
2. **`scripts/dev/paparazzi-diff.sh` has been run and its summary presented to the user for approval** —
   report the most-divergent snapshots (AE%) and whether each change is intended; **the human must
   approve the screenshot changes** (and, if goldens need updating, explicitly OK the re-record —
   never re-record goldens on your own).
3. **The human has explicitly approved the push itself.**

Present the verify.sh result and the paparazzi-diff.sh summary, then wait for the human's go-ahead.
Committing is fine when asked; pushing is gated on the above.

**Push the `sage` submodule too.** The main repo pins `sage` by commit hash. If you push a
main-repo commit whose gitlink points at a `sage` commit that isn't on the `sage` remote, CI's
submodule-init step fails (`upload-pack: not our ref …`) and the whole pipeline goes red. So
whenever the main repo is pushed, ensure the pinned `sage` commit is already pushed to
`git@github.com:sigmabeta/sage.git` first — `cd sage && git push origin HEAD:main`, then verify with
`git branch -r --contains <pinned-hash>`.

## Agent skills

### Issue tracker

Configured in the agent's machine-level instructions, not in this repo. `.scratch/` is read-only
legacy history; never write new tickets there.

### Triage labels

Five canonical roles, label strings equal to role names. See `docs/agents/triage-labels.md`.

### Domain docs

Single-context: root `GLOSSARY.md` + `docs/adr/`. See `docs/agents/domain.md`.
