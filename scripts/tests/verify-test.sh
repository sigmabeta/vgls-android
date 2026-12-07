#!/usr/bin/env bash
#
# verify-test.sh — tests for scripts/ci/verify.sh without a build, a device or a network.
#
# Runs the real scripts/ci/verify.sh (and the SAGE library it sources) in a throwaway app root from
# SAGE's shared harness (sage/scripts/app-test/), with a stub ./gradlew, a stub `rm` and a throwaway
# HOME. Whole-run output is compared with golden/<case>.txt (times and dates normalised;
# APP_TEST_UPDATE_GOLDEN=1 rewrites them, review the diff).
#
# Usage: bash scripts/tests/verify-test.sh
set -uo pipefail

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO="$(cd "$HERE/../.." && pwd)"
# shellcheck source=/dev/null
. "$REPO/sage/scripts/app-test/harness.sh"

app_test_init "$REPO"

# The stub rm first on PATH: a missing output-folder guard shows up as a recorded call, not as damage.
mkdir -p "$APP_TEST_TMP/bin"
cp "$APP_TEST_SAGE/scripts/tests/stubs/rm" "$APP_TEST_TMP/bin/rm"
chmod +x "$APP_TEST_TMP/bin/rm"
app_test_path_prepend "$APP_TEST_TMP/bin"

# The files the app's real build leaves, which verify.sh collects.
export STUB_OUTPUTS="mod-a/build/reports/detekt/detekt.html
mod-a/build/paparazzi/failures/diff.png
sage/build/reports/submodule-only.txt
apps/android/build/outputs/apk/debug/app-debug.apk
apps/android/build/outputs/apk/release/app-release.apk"

# device_stub <axis>: a stub scripts/benchmark/device-<axis>.sh that leaves the current run's
# document and exits with STUB_DEVICE_RC (3 = skipped, no device).
device_stub() {
  mkdir -p "$APP/scripts/benchmark"
  {
    echo '#!/usr/bin/env bash'
    echo "mkdir -p \"build/perfbench-device/$1/current\""
    echo "echo '{}' >\"build/perfbench-device/$1/current/result.json\""
    echo 'exit "${STUB_DEVICE_RC:-0}"'
  } >"$APP/scripts/benchmark/device-$1.sh"
  chmod +x "$APP/scripts/benchmark/device-$1.sh"
  git -C "$APP" add -A
  git -C "$APP" commit -q -m "stub device-$1"
}

# new_case <name> [no-sage]: a fresh app root holding the real scripts/ci/verify.sh and the device
# stubs. `no-sage` leaves the submodule out, for the not-initialised case.
new_case() {
  if [ "${2:-}" = no-sage ]; then
    app_test_new_app "$1" --no-sage
  else
    app_test_new_app "$1"
    export STUB_RM_SAFE="$APP_TEST_CASE"
    device_stub ui
    device_stub startup
  fi
}

# ---- the task list and flags ----------------------------------------------
new_case list
app_test_run -- --list
assert_rc "--list exits 0" 0 "$RC"
assert_eq "--list prints the task names in order" \
  "strings ktlint detekt screenshot host-test shared-build benchmark-compile benchmark-module apk apk-release device-ui device-startup" \
  "$(printf '%s' "$OUT" | tr '\n' ' ' | sed 's/ $//')"

new_case unknown-option
app_test_run -- --bogus
assert_rc "an unknown option exits 2" 2 "$RC"

# ---- a full passing run ---------------------------------------------------
new_case passing
app_test_run --
assert_rc "a passing run exits 0" 0 "$RC"
assert_golden passing
assert_contains "gradle gets the task args then the shared flags" "$CALLS" \
  "gradlew :apps:android:assembleDebug --build-cache --console=plain"
assert_file "reports collated per module" "$APP/build/verification/reports/mod-a/detekt/detekt.html"
assert_file "paparazzi output collated" "$APP/build/verification/paparazzi/mod-a/failures/diff.png"
assert_file "debug APK collated" "$APP/build/verification/apk/app-debug.apk"
assert_file "release APK collated" "$APP/build/verification/apk-release/app-release.apk"
assert_no_file "the submodule's own build is pruned" "$APP/build/verification/reports/sage"
assert_contains "host-test runs" "$CALLS" "gradlew hostTest --continue --build-cache"
assert_contains "benchmark-compile runs" "$CALLS" "gradlew :apps:android:compileBenchmarkKotlin"
assert_contains "benchmark-module runs" "$CALLS" "gradlew :benchmark:compileBenchmarkKotlin"
assert_no_file "no device output without the device tasks" "$APP/build/verification/device-ui"
assert_no_file "device tasks are opt-in" "$APP/build/verification/logs/device-ui.log"

# ---- a failing task does not stop the others ------------------------------
new_case failing
app_test_run STUB_FAIL=detekt --
assert_rc "a failing task fails the run" 1 "$RC"
assert_golden failing
assert_contains "later tasks still ran" "$CALLS" ":apps:android:assembleRelease"

# ---- the opt-in device tasks ----------------------------------------------
new_case device
app_test_run -- --device-ui --device-startup
assert_rc "device tasks passing exits 0" 0 "$RC"
assert_golden device
assert_file "device-ui result collated" "$APP/build/verification/device-ui/result.json"
assert_file "device-startup result collated" "$APP/build/verification/device-startup/result.json"

new_case device-skip
app_test_run STUB_DEVICE_RC=3 -- --device-ui --device-startup
assert_rc "no device (exit 3) is SKIP, not a failure" 0 "$RC"
assert_golden device-skip
assert_contains "the skip is a SKIP row" "$(grep -E '^  device-ui ' "$APP/build/verification/summary.txt")" "SKIP"

new_case device-fail
app_test_run STUB_DEVICE_RC=1 -- device-startup
assert_rc "a failing device task fails the run" 1 "$RC"
assert_contains "…as FAIL" "$(grep -E '^  device-startup ' "$APP/build/verification/summary.txt")" "FAIL"

new_case device-by-name
app_test_run -- device-ui
assert_rc "naming a device task selects it" 0 "$RC"
assert_file "…and only it ran" "$APP/build/verification/logs/device-ui.log"
assert_no_file "…not the other" "$APP/build/verification/logs/device-startup.log"

new_case exit3-mandatory
printf '#!/usr/bin/env bash\nexit 3\n' >"$APP/gradlew"
app_test_run -- detekt
assert_rc "a mandatory task exiting 3 fails the run" 1 "$RC"

# ---- --skip-apps, --rerun, a task filter ----------------------------------
new_case skip-apps
app_test_run -- --skip-apps
assert_rc "--skip-apps exits 0" 0 "$RC"
assert_contains "--skip-apps keeps the benchmark compiles" "$CALLS" ":benchmark:compileBenchmarkKotlin"
assert_no_file "--skip-apps builds no APK" "$APP/build/verification/apk"
assert_no_file "--skip-apps builds no release APK" "$APP/build/verification/apk-release"
assert_contains "--skip-apps keeps the light tasks" "$CALLS" ":apps:jvm:classes"

new_case rerun
app_test_run -- --rerun detekt
assert_rc "--rerun exits 0" 0 "$RC"
assert_contains "--rerun adds --rerun-tasks" "$CALLS" \
  "gradlew detekt --continue --build-cache --console=plain --rerun-tasks"
assert_eq "a task filter runs only the named task" 1 "$(printf '%s\n' "$CALLS" | wc -l | tr -d ' ')"
assert_no_file "a partial run does not collect paparazzi output" "$APP/build/verification/paparazzi"

new_case verify-out
export VERIFY_OUT="$APP_TEST_CASE/elsewhere"
app_test_run -- detekt
assert_rc "VERIFY_OUT run exits 0" 0 "$RC"
assert_file "VERIFY_OUT moves the output" "$APP_TEST_CASE/elsewhere/summary.txt"
assert_no_file "VERIFY_OUT leaves the default folder alone" "$APP/build/verification"
unset VERIFY_OUT

# ---- the output guard is active -------------------------------------------
new_case guard
export VERIFY_OUT="$APP"
app_test_run -- detekt
assert_rc "an output folder equal to the repo is refused" 2 "$RC"
assert_eq "…and nothing ran" "" "$CALLS"
unset VERIFY_OUT

# ---- a missing submodule is explained, not a cascade of errors ------------
new_case no-sage no-sage
app_test_run --
assert_rc "a missing submodule exits 2" 2 "$RC"
assert_eq "no output on stdout" "" "$OUT"
assert_eq "the error says how to fix it" \
  "error: the SAGE submodule is not initialised (sage/scripts/verify-lib.sh is missing).
       run: git submodule update --init --recursive" "$ERR"

app_test_summary
