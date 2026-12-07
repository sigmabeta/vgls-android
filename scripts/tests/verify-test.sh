#!/usr/bin/env bash
#
# verify-test.sh — tests for the repo's verify.sh without a build or a device.
#
# Runs the real verify.sh (and the SAGE library it sources) in a throwaway app root with a stub
# `./gradlew`, a stub `rm` and a throwaway HOME, under /bin/bash. Same approach as
# sage/scripts/tests/verify-lib-test.sh: whole-run output is compared with golden/<case>.txt
# (times and dates normalised; UPDATE_GOLDEN=1 rewrites them, review the diff).
#
# Usage: /bin/bash scripts/tests/verify-test.sh
set -uo pipefail

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO="$(cd "$HERE/../.." && pwd)"
GOLDEN="$HERE/golden"
SAGE_STUBS="$REPO/sage/scripts/tests/stubs"

TMP_LOGICAL="$(mktemp -d)"
TMP="$(cd "$TMP_LOGICAL" && pwd -P)"
trap '/bin/rm -rf "$TMP_LOGICAL"' EXIT
export HOME="$TMP/home"
mkdir -p "$HOME"
export GIT_CONFIG_GLOBAL=/dev/null GIT_CONFIG_NOSYSTEM=1

PASSED=0
FAILED=0
ok() { PASSED=$((PASSED + 1)); }
bad() { FAILED=$((FAILED + 1)); echo "FAIL: $*" >&2; }
assert_eq() { if [ "$2" = "$3" ]; then ok; else bad "$1: expected '$2', got '$3'"; fi; }
assert_contains() { case "$2" in *"$3"*) ok ;; *) bad "$1: expected to contain '$3' in:"$'\n'"$2" ;; esac; }
assert_file() { if [ -e "$2" ]; then ok; else bad "$1: missing $2"; fi; }
assert_no_file() { if [ -e "$2" ]; then bad "$1: unexpected $2"; else ok; fi; }

# new_case <name> [no-sage]: a fresh app root holding the real verify.sh and a copy of the library.
new_case() {
  CASE_DIR="$TMP/$1"
  ROOT="$CASE_DIR/app"
  export STUB_DIR="$CASE_DIR/stub"
  export STUB_RM_SAFE="$CASE_DIR"
  mkdir -p "$ROOT" "$STUB_DIR" "$CASE_DIR/bin"
  mkdir -p "$ROOT/scripts/ci"
  cp "$REPO/scripts/ci/verify.sh" "$ROOT/scripts/ci/verify.sh"
  if [ "${2:-}" != no-sage ]; then
    mkdir -p "$ROOT/sage/scripts"
    cp "$REPO/sage/scripts/verify-lib.sh" "$ROOT/sage/scripts/verify-lib.sh"
  fi
  cp "$HERE/stubs/gradlew" "$ROOT/gradlew"
  mkdir -p "$ROOT/scripts/benchmark"
  cp "$HERE/stubs/device.sh" "$ROOT/scripts/benchmark/device-ui.sh"
  cp "$HERE/stubs/device.sh" "$ROOT/scripts/benchmark/device-startup.sh"
  chmod +x "$ROOT/scripts/benchmark/"*.sh
  cp "$SAGE_STUBS/rm" "$CASE_DIR/bin/rm"
  chmod +x "$ROOT/gradlew" "$CASE_DIR/bin/rm"
  unset STUB_FAIL STUB_DEVICE_RC VERIFY_OUT
}

run_case() {
  (cd "$ROOT" || exit 99; PATH="$CASE_DIR/bin:$PATH" /bin/bash scripts/ci/verify.sh "$@") \
    >"$CASE_DIR/stdout" 2>"$CASE_DIR/stderr" </dev/null
  RC=$?
  OUT_TXT="$(cat "$CASE_DIR/stdout")"
  ERR_TXT="$(cat "$CASE_DIR/stderr")"
}
gradle_log() { cat "$STUB_DIR/gradle.log" 2>/dev/null || true; }

normalise() {
  sed -E \
    -e "s# in [0-9]+s# in Ns#" \
    -e "s# +[0-9]+s\$# Ns#" \
    -e "s#^Verification summary — .*#Verification summary — DATE#" \
    -e "s#$CASE_DIR#<CASE>#g"
}

assert_golden() { # name
  local name="$1" got want
  got="$(
    echo "exit: $RC"
    echo "--- stdout"; printf '%s\n' "$OUT_TXT" | normalise
    echo "--- stderr"; printf '%s\n' "$ERR_TXT" | normalise
    echo "--- summary.txt"; normalise <"$ROOT/build/verification/summary.txt" 2>/dev/null
    echo "--- files"; (cd "$ROOT/build/verification" 2>/dev/null && find . -type f | LC_ALL=C sort)
  )"
  if [ -n "${UPDATE_GOLDEN:-}" ]; then
    printf '%s\n' "$got" >"$GOLDEN/$name.txt"; ok
  elif [ ! -f "$GOLDEN/$name.txt" ]; then
    bad "golden/$name.txt is missing (UPDATE_GOLDEN=1 writes it)"
  else
    want="$(cat "$GOLDEN/$name.txt")"
    if [ "$want" = "$got" ]; then ok; else
      bad "golden $name differs:"$'\n'"$(diff <(printf '%s\n' "$want") <(printf '%s\n' "$got") || true)"
    fi
  fi
}

# ---- the task list and flags ----------------------------------------------
new_case list
run_case --list
assert_eq "--list exits 0" "0" "$RC"
assert_eq "--list prints the task names in order" \
  "ktlint detekt screenshot host-test shared-build benchmark-compile benchmark-module apk apk-release device-ui device-startup" "$(printf '%s' "$OUT_TXT" | tr '\n' ' ' | sed 's/ $//')"

new_case unknown-option
run_case --bogus
assert_eq "an unknown option exits 2" "2" "$RC"

# ---- a full passing run ---------------------------------------------------
new_case passing
run_case
assert_eq "a passing run exits 0" "0" "$RC"
assert_golden passing
assert_contains "gradle gets the task args then the shared flags" "$(gradle_log)" \
  "gradlew :apps:android:assembleDebug --build-cache --console=plain"
assert_file "reports collated per module" "$ROOT/build/verification/reports/mod-a/detekt/detekt.html"
assert_file "paparazzi output collated" "$ROOT/build/verification/paparazzi/mod-a/failures/diff.png"
assert_file "debug APK collated" "$ROOT/build/verification/apk/app-debug.apk"
assert_file "release APK collated" "$ROOT/build/verification/apk-release/app-release.apk"
assert_no_file "the submodule's own build is pruned" "$ROOT/build/verification/reports/sage"
assert_contains "host-test runs" "$(gradle_log)" "gradlew hostTest --continue --build-cache"
assert_contains "benchmark-compile runs" "$(gradle_log)" "gradlew :apps:android:compileBenchmarkKotlin"
assert_contains "benchmark-module runs" "$(gradle_log)" "gradlew :benchmark:compileBenchmarkKotlin"
assert_no_file "no device output without the device tasks" "$ROOT/build/verification/device-ui"
assert_no_file "device tasks are opt-in" "$ROOT/build/verification/logs/device-ui.log"

# ---- a failing task does not stop the others ------------------------------
new_case failing
export STUB_FAIL="detekt"
run_case
assert_eq "a failing task fails the run" "1" "$RC"
assert_golden failing
assert_contains "later tasks still ran" "$(gradle_log)" ":apps:android:assembleRelease"
unset STUB_FAIL

# ---- the opt-in device tasks ----------------------------------------------
new_case device
run_case --device-ui --device-startup
assert_eq "device tasks passing exits 0" "0" "$RC"
assert_golden device
assert_file "device-ui result collated" "$ROOT/build/verification/device-ui/result.json"
assert_file "device-startup result collated" "$ROOT/build/verification/device-startup/result.json"

new_case device-skip
export STUB_DEVICE_RC=3
run_case --device-ui --device-startup
assert_eq "no device (exit 3) is SKIP, not a failure" "0" "$RC"
assert_golden device-skip
assert_contains "the skip is a SKIP row" "$(grep -E '^  device-ui ' "$ROOT/build/verification/summary.txt")" "SKIP"
unset STUB_DEVICE_RC

new_case device-fail
export STUB_DEVICE_RC=1
run_case device-startup
assert_eq "a failing device task fails the run" "1" "$RC"
assert_contains "…as FAIL" "$(grep -E '^  device-startup ' "$ROOT/build/verification/summary.txt")" "FAIL"
unset STUB_DEVICE_RC

new_case device-by-name
run_case device-ui
assert_eq "naming a device task selects it" "0" "$RC"
assert_file "…and only it ran" "$ROOT/build/verification/logs/device-ui.log"
assert_no_file "…not the other" "$ROOT/build/verification/logs/device-startup.log"

new_case exit3-mandatory
printf '#!/usr/bin/env bash\nexit 3\n' >"$ROOT/gradlew"
run_case detekt
assert_eq "a mandatory task exiting 3 fails the run" "1" "$RC"

# ---- --skip-apps, --rerun, a task filter ----------------------------------
new_case skip-apps
run_case --skip-apps
assert_eq "--skip-apps exits 0" "0" "$RC"
assert_contains "--skip-apps keeps the benchmark compiles" "$(gradle_log)" ":benchmark:compileBenchmarkKotlin"
assert_no_file "--skip-apps builds no APK" "$ROOT/build/verification/apk"
assert_no_file "--skip-apps builds no release APK" "$ROOT/build/verification/apk-release"
assert_contains "--skip-apps keeps the light tasks" "$(gradle_log)" ":apps:jvm:classes"

new_case rerun
run_case --rerun detekt
assert_eq "--rerun exits 0" "0" "$RC"
assert_contains "--rerun adds --rerun-tasks" "$(gradle_log)" "gradlew detekt --continue --build-cache --console=plain --rerun-tasks"
assert_eq "a task filter runs only the named task" "1" "$(gradle_log | wc -l | tr -d ' ')"
assert_no_file "a partial run does not collect paparazzi output" "$ROOT/build/verification/paparazzi"

new_case verify-out
export VERIFY_OUT="$CASE_DIR/elsewhere"
run_case detekt
assert_eq "VERIFY_OUT run exits 0" "0" "$RC"
assert_file "VERIFY_OUT moves the output" "$CASE_DIR/elsewhere/summary.txt"
assert_no_file "VERIFY_OUT leaves the default folder alone" "$ROOT/build/verification"
unset VERIFY_OUT

# ---- the output guard is active -------------------------------------------
new_case guard
export VERIFY_OUT="$ROOT"
run_case detekt
assert_eq "an output folder equal to the repo is refused" "2" "$RC"
assert_eq "…and nothing ran" "" "$(gradle_log)"
unset VERIFY_OUT

# ---- a missing submodule is explained, not a cascade of errors ------------
new_case no-sage no-sage
run_case
assert_eq "a missing submodule exits 2" "2" "$RC"
assert_eq "no output on stdout" "" "$OUT_TXT"
assert_eq "the error says how to fix it" \
  "error: the SAGE submodule is not initialised (sage/scripts/verify-lib.sh is missing).
       run: git submodule update --init --recursive" "$ERR_TXT"

echo "verify-test: $PASSED passed, $FAILED failed"
[ "$FAILED" -eq 0 ]
