import org.jetbrains.kotlin.gradle.plugin.KotlinDependencyHandler
import java.time.Duration

plugins {
    alias(libs.plugins.sage.kmp)
    // SAGE's UI-test rails: the specs in src/jvmTest run on the desktop JVM (jvmTest) and are mirrored
    // onto the device (androidDeviceTest), with the compose-test and instrumentation dependencies.
    alias(libs.plugins.sage.compose.uitest)
    // The test graph is a Metro @DependencyGraph declared in the test source sets.
    alias(libs.plugins.metro)
}

// What the test graph needs to host the real shell: every screen's ViewModel (through the scaffold and
// the feature modules), the VGLS data layer over a fake API, and the leaf bindings the apps otherwise
// provide. The two test trees cannot depend on each other, so both get the same list.
val harnessDependencies: KotlinDependencyHandler.() -> Unit = {
    implementation(libs.sage.testing.uitestHarness)
    implementation(libs.sage.testing.testSupport)

    // --- The shell and its screens (enumerated so Metro aggregates their @ContributesIntoMap VMs) ---
    implementation(projects.vgls.android.scaffold.real)
    implementation(projects.vgls.android.nav.real)
    implementation(projects.vgls.android.licenses.real)
    implementation(projects.vgls.android.viewmodel.real)
    implementation(projects.vgls.common.viewmodel.real)
    implementation(projects.vgls.android.ui.components.api)
    implementation(projects.vgls.android.ui.list.api)
    implementation(projects.features.browse.real)
    implementation(projects.features.composers.detail.real)
    implementation(projects.features.composers.list.real)
    implementation(projects.features.difficulty.list.real)
    implementation(projects.features.difficulty.values.real)
    implementation(projects.features.favorites.real)
    implementation(projects.features.games.detail.real)
    implementation(projects.features.games.list.real)
    implementation(projects.features.home.real)
    implementation(projects.features.menu.real)
    implementation(projects.features.offline.content.real)
    implementation(projects.features.offline.updates.real)
    implementation(projects.features.parts.real)
    implementation(projects.features.search.real)
    implementation(projects.features.songs.detail.real)
    implementation(projects.features.songs.list.real)
    implementation(projects.features.tags.list.real)
    implementation(projects.features.tags.songs.real)
    implementation(projects.features.tags.values.real)
    implementation(projects.features.updates.real)
    implementation(projects.features.viewer.real)
    implementation(projects.features.topbar.real)
    implementation(projects.features.navbar.real)

    // --- The data layer, over the fake API ---
    implementation(projects.vgls.common.repository.real)
    implementation(projects.vgls.android.repository.di)
    implementation(projects.vgls.android.conversion.di)
    implementation(projects.vgls.android.database.di)
    implementation(projects.vgls.common.database.api)
    implementation(projects.vgls.common.network.api)
    implementation(projects.vgls.common.network.fake)
    implementation(projects.vgls.common.downloader.api)
    implementation(projects.vgls.common.downloader.fake)
    // The viewer's sheet decoder seam, which the harness fills with flat-colour Pages.
    implementation(projects.vgls.android.pdf.api)
    implementation(libs.sage.common.pdf)
    implementation(projects.vgls.common.nav.api)
    implementation(projects.vgls.common.model.api)
    implementation(projects.vgls.common.offline.real)
    implementation(projects.vgls.common.environment.api)
    implementation(projects.vgls.common.urlinfo.real)
    implementation(projects.vgls.common.versions.real)
    implementation(projects.vgls.common.notif.api)
    implementation(projects.vgls.common.appcomm.real)
    implementation(projects.vgls.common.settings.display.real)
    implementation(projects.vgls.common.settings.part.real)
    implementation(projects.vgls.common.strings.api)
    implementation(projects.vgls.common.wakelocks.fake)
    implementation(projects.vgls.common.analytics.fake)
    implementation(libs.room.runtime)

    // --- SAGE ---
    implementation(libs.sage.common.di)
    implementation(libs.sage.common.appinfo)
    implementation(libs.sage.common.time)
    implementation(libs.sage.common.events)
    implementation(libs.sage.common.debug)
    implementation(libs.sage.common.logging)
    implementation(libs.sage.common.analytics)
    implementation(libs.sage.common.appcomm)
    implementation(libs.sage.common.coroutines)
    implementation(libs.sage.common.coroutines.bindings)
    implementation(libs.sage.common.viewmodel.factory)
    implementation(libs.sage.common.connectivity)
    implementation(libs.sage.common.storage.common)
    implementation(libs.sage.common.ui.strings)
    implementation(libs.sage.common.ui.perfCompose)
    implementation(libs.sage.common.ui.components)

    implementation(libs.metrox.viewmodel)
    implementation(libs.metrox.viewmodel.compose)
    implementation(libs.coil.kt.core)
    // SingletonImageLoader, which the shell's images resolve through.
    implementation(libs.coil.kt.meta)
    implementation(libs.kotlinx.coroutines.core)
}

kotlin {
    android {
        namespace = "com.vgleadsheets.uitest"
    }

    sourceSets {
        named("jvmTest") {
            // Desktop-only harness parts (the Room driver, Swing's Main dispatcher), not mirrored onto the device.
            kotlin.srcDir("src/jvmTest/desktop")
            dependencies {
                harnessDependencies()
                implementation(kotlin("test"))
                implementation(libs.sqlite.bundled)
                // Dispatchers.Main, which the ViewModels post to, as the desktop app has it.
                implementation(libs.kotlinx.coroutines.swing)
            }
        }

        named("androidDeviceTest") {
            dependencies { harnessDependencies() }
        }
    }
}

// A spec that never settles fails the build instead of holding the build lane.
tasks.withType<Test>().named { it == "jvmTest" }.configureEach {
    timeout.set(Duration.ofMinutes(15))
}
