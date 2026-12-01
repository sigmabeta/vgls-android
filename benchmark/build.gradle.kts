plugins {
    alias(libs.plugins.android.test)
    // `com.android.test` is not one of SAGE's convention modules, so it opts into detekt itself. ktlint
    // is applied to every subproject by the root build, so it needs no entry here.
    alias(libs.plugins.detekt)
}

detekt {
    config.setFrom("$rootDir/detekt-config.yml")
    baseline = file("detekt-baseline.xml")
}

android {
    // Not the app's package (`com.vgleadsheets.benchmark`): this is the test APK, and the two install side by side.
    namespace = "com.vgleadsheets.benchmark.macro"
    compileSdk = 37

    defaultConfig {
        minSdk = 26
        targetSdk = 36
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    targetProjectPath = ":apps:android"
    @Suppress("UnstableApiUsage")
    experimentalProperties["android.experimental.self-instrumenting"] = true

    buildTypes {
        // Match the app's benchmark variant by name. Not debuggable: the test APK runs the harness's own
        // Kotlin (gestures, settle polling, metric extraction) in a process of its own, and ART runs a
        // debuggable app's code several times slower, which skews what a Scenario measures around it.
        create("benchmark") {
            isDebuggable = false
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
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
