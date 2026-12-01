package com.vgleadsheets.benchmark.macro

import androidx.test.ext.junit.runners.AndroidJUnit4
import net.sigmabeta.sage.perfbench.device.DeviceBench
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Measures cold and warm launch up to Time to first content and writes one perfbench
 * `results-startup.json` (device fingerprint, Fixture hash, `startup` axis) to the run's additional test
 * output directory. The benchmark build reports the Activity fully drawn when Home composes its first
 * image-bearing row; the recipes live in [VglsScenarios]; the driver is SAGE's `DeviceBench`.
 *
 * Run via `scripts/benchmark/device-startup.sh` (see `docs/benchmark-app.md`). It shares no state with
 * [UiScrollBenchmark]: either axis runs, and fails, without the other.
 */
@RunWith(AndroidJUnit4::class)
class StartupBenchmark {
    private val bench = DeviceBench(VglsScenarios.app, this::class.java, VglsScenarios.allIds)

    @Test
    fun coldAndWarmStartup() = bench.startup(VglsScenarios.startupScenarios)
}
