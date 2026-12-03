plugins {
    alias(libs.plugins.sage.kmp)
}

kotlin {
    android {
        namespace = "com.vgleadsheets.pdf"
    }

    sourceSets {
        // The part cache-key hook. SAGE's :common:pdf owns the Coil PDF fetcher, keyer, per-page decoders
        // and the whole-document region decoders; the viewer's seam is in :vgls:android:pdf:api.
        named("commonMain") {
            dependencies {
                api(libs.sage.common.pdf)
                implementation(libs.coil.kt.core)
                implementation(libs.okio)
                implementation(projects.vgls.common.downloader.api)
                implementation(projects.vgls.common.urlinfo.real)
                implementation(projects.vgls.common.trace.api)
            }
        }
        named("androidMain") {
            dependencies {
                implementation(libs.coil.kt.core)
                implementation(libs.androidx.core.ktx)
                implementation(projects.vgls.android.bitmaps.real)
                implementation(libs.sage.common.debug)
                implementation(libs.sage.common.logging)
                implementation(projects.vgls.common.repository.real)
            }
        }
        named("jvmTest") {
            dependencies {
                implementation(kotlin("test"))
                implementation(libs.okio.fakefilesystem)
            }
        }
    }
}
