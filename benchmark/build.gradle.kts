plugins {
    alias(libs.plugins.sage.android.benchmark)
}

android {
    // Not the app's package (`com.vgleadsheets.benchmark`): this is the test APK, and the two install side by side.
    namespace = "com.vgleadsheets.benchmark.macro"

    defaultConfig {
        // The shared plugin suppresses emulator errors; VGLS benchmarks run on the device farm and want them.
        testInstrumentationRunnerArguments.remove("androidx.benchmark.suppressErrors")
    }

    targetProjectPath = ":apps:android"
}

dependencies {
    implementation(libs.androidx.test.ext.junit)
    implementation(libs.androidx.test.runner)
    implementation(libs.androidx.test.uiautomator)
    implementation(libs.androidx.benchmark.macro.junit4)
    // SAGE's device-side benchmark driver: gestures, launching, measuring and writing the result.
    // It exports the macrobenchmark / UiAutomator / test-runner libraries the Scenarios use.
    implementation(libs.sage.testing.perfbenchDevice)
    // `DeepLink.SCHEME`, so the benchmark names the scheme the app registers rather than a copy that can drift.
    implementation(projects.vgls.common.nav.api)
    // The trace-section names the app opens, so a Scenario sums the same strings.
    implementation(projects.vgls.common.trace.api)
    // The restore/reset broadcast parsers and the Fixture hash recorder (host-tested there).
    implementation(projects.vgls.common.fixture.api)
    // The Fixture itself: the benchmark picks its Scenarios' targets from the generated catalog.
    implementation(projects.vgls.common.fixture.real)
}
