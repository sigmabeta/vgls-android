plugins {
    alias(libs.plugins.sage.kmp)
}

kotlin {
    android {
        namespace = "com.vgleadsheets.images.api"
    }

    sourceSets {
        // The placeholder Sheet's config, which screens build without the Coil fetchers in :real.
        named("commonMain") {
            dependencies {
                api(libs.kotlinx.collections.immutable)
                api(libs.sage.common.images)
            }
        }
    }
}
