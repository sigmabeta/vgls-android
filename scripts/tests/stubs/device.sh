#!/usr/bin/env bash
# Stub scripts/benchmark/device-{ui,startup}.sh: leaves the current run's document and exits with
# STUB_DEVICE_RC (3 = skipped, no device).
axis="$(basename "$0" .sh)"; axis="${axis#device-}"
mkdir -p "build/perfbench-device/$axis/current"
echo "{}" >"build/perfbench-device/$axis/current/result.json"
exit "${STUB_DEVICE_RC:-0}"
