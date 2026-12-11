#!/usr/bin/env bash
#
# device-startup.sh — run the on-device startup benchmark (cold and warm launch) on the benchmark build.
#
# The flow (devices, exit codes, options) is SAGE's shared device script:
# sage/testing/perfbench/scripts/device-common.sh. This wrapper only names what is VGLeadSheets'.
# It runs on every attached device and measures each once. See docs/benchmark-app.md.
#
# Usage:
#   scripts/benchmark/device-startup.sh [--scenario <id>]
#                                     [--iterations <n>]
#
# Exit 3 means skipped (no device), not failed.
set -uo pipefail
AXIS="startup"
TEST_CLASS="com.vgleadsheets.benchmark.macro.StartupBenchmark"
source "${BASH_SOURCE[0]%/*}/../../sage/testing/perfbench/scripts/device-common.sh"
benchmark_device_main "$@"
