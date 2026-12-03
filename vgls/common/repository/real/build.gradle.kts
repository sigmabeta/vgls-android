plugins {
    alias(libs.plugins.sage.kmp)
}

kotlin {
    android {
        namespace = "com.vgleadsheets.common.repository"
    }

    sourceSets {
        named("commonMain") {
            dependencies {
                api(projects.vgls.common.model.api)
                api(libs.sage.common.settings.general)

                implementation(projects.vgls.common.appcomm.real)
                implementation(libs.sage.common.connectivity)
                implementation(projects.vgls.common.conversion.api)
                implementation(projects.vgls.common.database.api)
                implementation(projects.vgls.common.downloader.api)
                implementation(libs.sage.common.logging)
                implementation(libs.sage.common.time)
                implementation(libs.sage.common.analytics)
                implementation(projects.vgls.common.strings.api)
                implementation(projects.vgls.common.network.api)
                implementation(libs.sage.common.storage.common)
            }
        }
        // DbUpdater, UpdateManager, OfflineRepository and RandomRepository use java.* APIs, so they stay here.
        named("jvmSharedMain") {
            dependencies {
                implementation(projects.vgls.common.notif.api)
            }
        }
        named("jvmTest") {
            dependencies {
                implementation(projects.vgls.common.testing)
                implementation(kotlin("test"))
                implementation(libs.kotlinx.coroutines.test)
                implementation(libs.sage.testing.testSupport)
            }
        }
    }
}
