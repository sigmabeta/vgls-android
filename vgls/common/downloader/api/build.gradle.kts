plugins {
    alias(libs.plugins.sage.kmp)
}

kotlin {
    android {
        namespace = "com.vgleadsheets.downloader.api"
    }

    sourceSets {
        named("jvmTest") {
            dependencies {
                implementation(kotlin("test"))
            }
        }
        named("commonMain") {
            dependencies {
                // The part lookup is pure Kotlin over the model, so the viewer shares it.
                api(projects.vgls.common.model.api)
                api(libs.okio)
                api(libs.sage.common.pdf)
            }
        }
    }
}
