plugins {
    alias(libs.plugins.sage.kmp)
}

kotlin {
    android {
        namespace = "com.vgleadsheets.settings.display"
    }

    sourceSets {
        named("commonMain") {
            dependencies {
                api(libs.sage.common.coroutines)
                api(projects.vgls.common.model.api)
                api(libs.sage.common.settings.general)
                api(libs.sage.common.storage.common)
            }
        }

        named("commonTest") {
            dependencies {
                implementation(kotlin("test"))
                implementation(libs.kotlinx.coroutines.test)
                implementation(libs.sage.testing.testSupport)
            }
        }
    }
}
