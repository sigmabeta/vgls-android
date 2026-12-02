buildscript {
    repositories {
        google()
        mavenCentral()
    }
}

// Lists all plugins used throughout the project without applying them.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.android.test) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.detekt) apply false
    alias(libs.plugins.firebase.crashlytics) apply false
    alias(libs.plugins.firebase.perf) apply false
    alias(libs.plugins.git.version) apply false
    alias(libs.plugins.gradle.publisher) apply false
    alias(libs.plugins.gms) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.ktlint) apply false
    alias(libs.plugins.paparazzi) apply false
}

// Host (JVM) tests for every module, picked up automatically: KMP `jvmTest` and plain JVM `test`.
// android `testDebugUnitTest` is left out (nothing uses it). The Paparazzi previews module is excluded: its snapshot tests have their own job and need the LFS goldens.
val hostTestTaskNames = setOf("jvmTest", "test")
val hostTestExcludedPaths = setOf(":vgls:android:ui:previews:real")
tasks.register("hostTest") {
    group = "verification"
    description = "Runs every module's JVM unit tests (not Paparazzi screenshot tests)."
    subprojects
        .filter { it.path !in hostTestExcludedPaths }
        .forEach { sub ->
            // Name-based lookup via withType keeps this lazy: a broad `tasks.matching` would realize
            // every registered task, including android ones that fail to create outside a real build.
            dependsOn(sub.tasks.withType<Test>().matching { it.name in hostTestTaskNames })
        }
}
