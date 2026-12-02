plugins {
    alias(libs.plugins.sage.kmp)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    android {
        namespace = "com.vgleadsheets.notif.api"
    }

    sourceSets {
        named("commonMain") {
            dependencies {
                implementation(libs.kotlinx.serialization.json)
                // Notif's title type is VglsStringId; its action is the sage GenericAction.
                api(projects.vgls.common.strings.api)
                api(libs.sage.common.appcomm)
                api(libs.sage.common.notif)
                api(libs.sage.common.logging)
                api(libs.sage.common.storage.common)
            }
        }

        named("commonTest") {
            dependencies {
                implementation(kotlin("test"))
                implementation(libs.kotlinx.coroutines.test)
            }
        }
    }
}
