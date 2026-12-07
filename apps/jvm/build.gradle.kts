import java.util.Properties

plugins {
    alias(libs.plugins.sage.jvm)
    alias(libs.plugins.metro)
    // Kotlin Compose compiler (shared with the Android UI) + JetBrains Compose desktop plugin
    // (provides compose.desktop.currentOs → the per-OS Skia native).
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.compose.multiplatform)
    // Generates DesktopBuildInfo: the tag-derived version every SAGE app shares (desktop platform digit),
    // with the branch, commit and commit time.
    alias(libs.plugins.sage.desktop.app)
}

sageDesktopApp {
    buildInfoPackage.set("com.vgleadsheets.jvm")
    // A build without git or a tag (a source archive) says so, rather than reading as version 0.0.0.
    fallbackVersionName.set("desktop")
    fallbackVersionCode.set(1)
    fallbackBranch.set("desktop")
}

compose.desktop {
    application {
        mainClass = "com.vgleadsheets.jvm.MainKt"
        // The vgm-metadata server for IGDB cover art, read by JvmNetworkModule; unset turns it off.
        vgmMetadataUrl()?.let { jvmArgs += "-Dvgm.metadata.url=$it" }
    }
}

/**
 * The vgm-metadata server root, from `vgm.metadata.url` in local.properties, a `-Pvgm.metadata.url`
 * Gradle property, or the VGM_METADATA_URL env var (in that order); null if none is set. At run
 * time the app also reads the VGM_METADATA_URL env var itself.
 */
fun vgmMetadataUrl(): String? {
    // Read local.properties through a tracked provider: a plain inputStream() read isn't a
    // configuration-cache input, so editing the file wouldn't invalidate a cached configuration
    // and the URL would silently stay unset until something else changed the build.
    val localPropertiesText = providers.fileContents(
        rootProject.layout.projectDirectory.file("local.properties"),
    ).asText.orNull
    val fromLocalProperties = localPropertiesText?.let { text ->
        Properties().apply { load(text.reader()) }.getProperty("vgm.metadata.url")
    }
    return (
        fromLocalProperties ?: findProperty("vgm.metadata.url") as String?
            ?: System.getenv("VGM_METADATA_URL")
    )
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
}

dependencies {
    // --- VGLS logic / data layer (all KMP now) ---
    implementation(projects.vgls.common.repository.real)
    implementation(projects.vgls.android.repository.di)
    implementation(projects.vgls.android.conversion.di)
    implementation(projects.vgls.android.database.di)
    implementation(projects.vgls.common.database.api)
    implementation(projects.vgls.common.network.api)
    implementation(projects.vgls.common.network.real)
    implementation(projects.vgls.common.network.fake)
    implementation(projects.vgls.common.downloader.api)
    implementation(projects.vgls.common.downloader.real)
    implementation(projects.vgls.common.downloader.fake)
    implementation(projects.vgls.common.offline.real)
    implementation(projects.vgls.common.environment.api)
    implementation(projects.vgls.common.urlinfo.real)
    implementation(projects.vgls.common.versions.real)
    implementation(projects.vgls.common.notif.api)
    implementation(projects.vgls.common.model.api)
    implementation(projects.vgls.common.appcomm.real)
    implementation(projects.vgls.common.settings.display.real)
    implementation(projects.vgls.common.settings.part.real)
    implementation(projects.vgls.common.wakelocks.api)
    implementation(projects.vgls.common.wakelocks.fake)

    // --- VGLS UI (KMP) ---
    implementation(projects.vgls.common.strings.api)
    implementation(projects.vgls.android.scaffold.real)
    implementation(projects.vgls.android.nav.real)
    implementation(projects.vgls.android.licenses.real)
    implementation(projects.vgls.android.viewmodel.real)
    implementation(projects.vgls.common.viewmodel.real)
    implementation(projects.vgls.android.ui.components.api)
    implementation(projects.vgls.android.ui.theme.api)
    implementation(projects.vgls.android.ui.list.api)
    implementation(projects.vgls.android.pdf.api)
    implementation(projects.vgls.android.pdf.real)
    implementation(projects.vgls.android.images.real)
    // Coil core: the desktop app builds its own ImageLoader (PDF keyer/fetcher + the PDFBox decoder)
    // and registers it via SingletonImageLoader — the JVM analog of apps/android's ImagesModule.
    implementation(libs.coil.kt.core)
    // Network images (IGDB cover art) through the shared ktor HttpClient.
    implementation(libs.coil.kt.ktor3)

    // Fake (no-op) analytics.
    implementation(projects.vgls.common.analytics.fake)

    // --- Feature modules (enumerated so Metro aggregates their @ContributesIntoMap VMs) ---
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

    // --- SAGE common (KMP) ---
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
    implementation(libs.sage.common.ui.iconsApi)
    implementation(libs.sage.common.ui.iconsReal)
    implementation(libs.sage.common.ui.perfCompose)
    implementation(libs.sage.common.ui.desktopWindow)

    // --- Metro ViewModel plumbing ---
    implementation(libs.metrox.viewmodel)
    implementation(libs.metrox.viewmodel.compose)
    implementation(libs.androidx.lifecycle.viewmodel)

    // --- Voyager navigation ---
    implementation(libs.voyager.navigator)
    implementation(libs.voyager.transitions)

    // --- Ktor (VGLS API) + kotlinx ---
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)
    implementation(libs.ktor.client.logging)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.swing)
    implementation(libs.kotlinx.datetime)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.okio)

    // --- Room JVM driver ---
    implementation(libs.room.runtime)
    implementation(libs.sqlite.bundled)

    // --- Compose Multiplatform desktop ---
    implementation(libs.jetbrains.compose.runtime)
    implementation(libs.jetbrains.compose.foundation)
    implementation(libs.jetbrains.compose.material3)
    implementation(libs.jetbrains.compose.ui)
    implementation(compose.desktop.currentOs)

    // Desktop data directory: per-OS location, and the rename seam the one-time move uses.
    implementation(libs.sage.common.app.dirs)
    implementation(libs.sage.common.atomic.files)

    testImplementation(libs.junit4)
    testImplementation(libs.sage.testing.testSupport)
}
