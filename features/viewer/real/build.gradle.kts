plugins {
    alias(libs.plugins.sage.kmp)
    alias(libs.plugins.sage.compose.kmp)
    alias(libs.plugins.metro)
    // Only for `compose.desktop.currentOs`: the JVM tests draw bitmaps, which need Skia's native library.
    alias(libs.plugins.compose.multiplatform)
}

kotlin {
    android {
        namespace = "com.vgleadsheets.ui.viewer"
    }

    sourceSets {
        named("commonMain") {
            dependencies {
                api(projects.vgls.common.analytics.api)
                api(libs.androidx.lifecycle.runtimeCompose)
                api(projects.vgls.common.wakelocks.api)
                api(projects.vgls.common.nav.api)
                implementation(projects.vgls.android.pdf.api)
                implementation(projects.vgls.common.downloader.api)
                implementation(projects.vgls.android.ui.components.api)
                implementation(libs.sage.common.ui.composables)
                implementation(libs.sage.common.ui.listScreens)
                implementation(projects.vgls.android.viewmodel.real)
                implementation(projects.vgls.android.bitmaps.real)
                implementation(libs.sage.common.appcomm)
                implementation(projects.vgls.common.appcomm.api)
                implementation(libs.sage.common.ui.iconsReal)
                implementation(libs.sage.common.pdf)
                // The Sheet is shown in SAGE's page strip, the same on Android and desktop.
                implementation(libs.sage.common.ui.pageStrip)
                implementation(projects.vgls.android.ui.theme.api)
                implementation(libs.sage.common.logging)
                implementation(libs.kotlinx.collections.immutable)
                implementation(libs.metrox.viewmodel)
                implementation(libs.metrox.viewmodel.compose)
                implementation(projects.vgls.common.strings.api)
                implementation(projects.vgls.common.settings.display.real)
                implementation(libs.sage.common.di)
                implementation(projects.vgls.android.images.api)
            }
        }
        named("jvmTest") {
            dependencies {
                implementation(kotlin("test"))
                implementation(libs.kotlinx.coroutines.test)
                implementation(compose.desktop.currentOs)
            }
        }
    }
}
