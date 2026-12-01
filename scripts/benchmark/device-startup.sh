#!/usr/bin/env bash
#
# device-startup.sh — run the on-device startup benchmark (cold and warm launch) on the benchmark build and gate on a regression.
#
# The flow (devices, Baselines, exit codes, options) is SAGE's shared device script:
# sage/testing/perfbench/scripts/device-common.sh. This wrapper only names what is VGLeadSheets'.
# It runs on every attached device and compares each with its own Baseline. See docs/benchmark-app.md.
#
# Usage:
#   scripts/benchmark/device-startup.sh [--record [--record-runs <n>]] [--threshold <ratio>] [--scenario <id>]
#                                     [--iterations <n>]
#
# Exit 3 means skipped (no device), not failed.
#
# Environment:
#   VGLS_PERF_BASELINE   Baseline root (default build/perfbench-baseline/device, uncommitted)
set -uo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
AXIS="startup"
TEST_CLASS="com.vgleadsheets.benchmark.macro.StartupBenchmark"
BENCHMARK_TASK=":benchmark:connectedBenchmarkAndroidTest"
ADDITIONAL_OUT="benchmark/build/outputs/connected_android_test_additional_output"
BASELINE_ENV_VAR="VGLS_PERF_BASELINE"
source "$ROOT/sage/testing/perfbench/scripts/device-common.sh"
benchmark_device_main "$@"
