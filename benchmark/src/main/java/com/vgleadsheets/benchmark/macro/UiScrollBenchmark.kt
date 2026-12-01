package com.vgleadsheets.benchmark.macro

import androidx.test.ext.junit.runners.AndroidJUnit4
import net.sigmabeta.sage.perfbench.device.DeviceBench
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Scrolls Home in the benchmark build and records frame timing plus the trace-section sums behind the
 * image and sheet composables. Every Scenario of the axis is written into one perfbench
 * `results-ui.json` (device fingerprint, Fixture hash, `ui` axis) in the run's additional test output
 * directory. The recipes live in [VglsScenarios]; the driver is SAGE's `DeviceBench`.
 *
 * Run via `scripts/benchmark/device-ui.sh` (see `docs/benchmark-app.md`). One Scenario:
 * `scripts/benchmark/device-ui.sh --scenario ui.home_scroll`.
 *
 * The startup axis gets its own class beside this one, so neither axis needs the other.
 */
@RunWith(AndroidJUnit4::class)
class UiScrollBenchmark {
    private val bench = DeviceBench(VglsScenarios.app, this::class.java, VglsScenarios.allIds)

    @Test
    fun scrollScenarios() = bench.ui(VglsScenarios.uiScenarios)
}
