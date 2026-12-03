plugins {
    alias(libs.plugins.sage.kmp)
    // The android Coil fetchers/logger are @Inject — apply Metro directly + sage.common.di in androidMain.
    alias(libs.plugins.metro)
}

kotlin {
    android {
        namespace = "com.vgleadsheets.images"
    }

    sourceSets {
        // Pure, multiplatform: the loading-indicator keyer (its config is in :api). Coil3 core is multiplatform; the concrete android fetchers/decoders live in
        // androidMain (registered into the app's ImageLoader; desktop registers its own/stub).
        named("commonMain") {
            dependencies {
                api(libs.coil.kt.core)
                api(libs.coil.kt.compose)
                api(libs.kotlinx.collections.immutable)
                api(projects.vgls.android.images.api)
                implementation(libs.sage.common.images)
            }
        }
        named("androidMain") {
            dependencies {
                api(libs.coil.kt.okhttp)
                api(projects.vgls.android.bitmaps.real)
                implementation(libs.androidx.core.ktx)
                implementation(libs.sage.common.images.coil)
                implementation(libs.sage.common.di)
            }
        }
    }
}
