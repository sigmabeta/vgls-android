#!/usr/bin/env bash
#
# verify.sh — run the same verification tasks CI runs, summarize pass/fail, and collate every
# task's artifacts (reports, Paparazzi diffs, the debug + release APKs) into one folder.
#
# Mirrors the verification jobs in .github/workflows/ci.yml. CI splits these across parallel jobs;
# locally they run sequentially and independently: a failing task does NOT stop the others, so one
# run gives you the full picture. Differences from CI, on purpose:
#   - The Gradle daemon is left on (faster local reruns; CI uses --no-daemon in throwaway containers).
#   - --max-workers is left at the machine default.
#   - Both `apk` (assembleDebug) and `apk-release` (assembleRelease) run. Release builds locally now
#     that Firebase is optional (no google-services.json -> Noop backend) and signing falls back to
#     the committed dev keystore — so the release APK is dev-signed, not upload-signed.
#   - CI's android-lint job (`:apps:android:lintRelease`) isn't a separate task here, but `apk-release`
#     compiles the same release variant; run `./gradlew :apps:android:lintRelease` for the lint checks.
#   - The Google Play publish path is not mirrored here (needs the Play + upload-signing secrets); it's
#     a separate CI workflow (.github/workflows/release.yml), as are the desktop installers and the
#     GitHub Release (.github/workflows/build-dist.yml, called by release.yml and nightly.yml).
#     `shared-build` (:apps:jvm:createDistributable) compiles the desktop/JVM target and assembles its
#     jpackage app image — cheap insurance against android-only leaks in commonMain, and against a
#     broken nativeDistributions config.
#
# The on-device `device-ui` and `device-startup` tasks (scripts/benchmark/device-{ui,startup}.sh) are NOT part
# of CI and are opt-in via --device-ui / --device-startup: each builds the minified benchmark APK, runs it on
# every attached phone and measures it once. They are
# independent: one failing does not discard the other's result. A script exits 3 for "skipped: no device",
# which is reported as SKIP and does not fail the run. Never use them where a farm run is in progress.
#
# Usage:
#   scripts/ci/verify.sh                       # run everything
#   scripts/ci/verify.sh host-test             # JVM unit tests only (every module's jvmTest/test; not Paparazzi)
#   scripts/ci/verify.sh detekt screenshot     # run only the named task(s)
#   scripts/ci/verify.sh --skip-apps           # everything except the heavy android builds (debug + release APK)
#   scripts/ci/verify.sh --rerun               # force every task to re-run (Gradle --rerun-tasks)
#   scripts/ci/verify.sh --device-ui           # also run the on-device Home scroll benchmark (opt-in, see below)
#   scripts/ci/verify.sh --device-startup      # also run the on-device cold and warm launch benchmark (opt-in)
#   scripts/ci/verify.sh --list                # list task names
#   VERIFY_OUT=/tmp/v scripts/ci/verify.sh     # override the output folder
#
set -uo pipefail

# The runner lives in the sage submodule. Without it (a clone made without --recurse-submodules)
# nothing below can run, so say what is wrong and how to fix it before sourcing.
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
if [ ! -f "$ROOT/sage/scripts/verify-lib.sh" ]; then
  echo "error: the SAGE submodule is not initialised (sage/scripts/verify-lib.sh is missing)." >&2
  echo "       run: git submodule update --init --recursive" >&2
  exit 2
fi
# shellcheck source=/dev/null
. "$ROOT/sage/scripts/verify-lib.sh"

VERIFY_ROOT="$ROOT"
# Match CI's caching posture (build cache on; the configuration cache is on in gradle.properties); plain console
# for grep-able logs.
VERIFY_GRADLE_FLAGS=(--build-cache --console=plain)

# name | kind | command.  kind=gradle -> run "./gradlew <cmd> <flags>"; kind=shell -> run <cmd> as-is.
# Order = cheapest feedback first, then the heavy android builds. Mirrors the CI jobs.
VERIFY_TASKS=(
  "strings|shell|sage/scripts/check-user-facing-strings.sh --string-id-type VglsStringId"
  # The download page generator against stub `gh` fixtures: no network, no build, no token.
  "download-page|shell|scripts/tests/gen-download-page-test.sh"
  "ktlint|gradle|ktlintCheck --continue"
  "detekt|gradle|detekt --continue"
  "screenshot|gradle|:vgls:android:ui:previews:real:verifyPaparazziDebug --continue"
  "host-test|gradle|hostTest --continue"
  "shared-build|gradle|:apps:jvm:createDistributable"
  # The benchmark variant's own sources (Fixture bindings, restore receiver); the minified APK is not built.
  "benchmark-compile|gradle|:apps:android:compileBenchmarkKotlin"
  # The :benchmark test module (Scenarios and the device driver glue). Its ktlint and detekt run in the two
  # tasks above, like every module. The minified benchmark APK is not built here.
  "benchmark-module|gradle|:benchmark:compileBenchmarkKotlin"
  "apk|gradle|:apps:android:assembleDebug"
  "apk-release|gradle|:apps:android:assembleRelease"
)
# The heavy android builds, skippable with --skip-apps.
VERIFY_HEAVY="apk apk-release"
VERIFY_FLAGS=("--device-ui|device-ui" "--device-startup|device-startup")
# On-device, opt-in, one row per axis. The library adds the "device-<axis>" rows, marks them opt-in,
# copies build/perfbench-device/<axis>/current into the output folder and describes them in the
# summary. The library reports exit 3 from an opt-in task as SKIP, which is the "no device" flag.
verify_device_tasks ui startup

# Artifacts the generic sweeps (build/reports, JUnit XML) don't cover: only from tasks that ran.
verify_collect() {
  # Paparazzi failure / diff images live under build/paparazzi, not build/reports.
  if verify_ran screenshot; then verify_collect_tree build/paparazzi paparazzi; fi
  # Debug APK.
  if verify_ran apk && [ -d apps/android/build/outputs/apk/debug ]; then
    mkdir -p "$VERIFY_OUT_DIR/apk"; cp -r apps/android/build/outputs/apk/debug/. "$VERIFY_OUT_DIR/apk/"
  fi
  # Release APK (dev-signed, no Firebase).
  if verify_ran apk-release && [ -d apps/android/build/outputs/apk/release ]; then
    mkdir -p "$VERIFY_OUT_DIR/apk-release"; cp -r apps/android/build/outputs/apk/release/. "$VERIFY_OUT_DIR/apk-release/"
  fi
}
verify_describe() {
  verify_desc paparazzi "screenshot diff/failure images (per module)"
  verify_desc apk "debug APK (apps/android)"
  verify_desc apk-release "release APK (apps/android, dev-signed)"
}

verify_main "$@"
