plugins {
    alias(libs.plugins.sage.kmp)
    alias(libs.plugins.metro)
}

kotlin {
    android {
        namespace = "com.vgleadsheets.remaster.songs.list"
    }

    sourceSets {
        named("commonMain") {
            dependencies {
                api(projects.vgls.common.analytics.api)
                api(libs.sage.common.images)
                api(libs.sage.common.list)
                api(projects.vgls.common.viewmodel.real)
                implementation(libs.metrox.viewmodel)
                api(projects.vgls.common.model.api)
                api(projects.vgls.common.nav.api)
                api(projects.vgls.common.repository.real)
                api(libs.sage.common.ui.components)
                api(projects.vgls.common.urlinfo.real)

                implementation(libs.sage.common.pdf)
                implementation(projects.vgls.common.strings.api)
                implementation(libs.sage.common.di)
            }
        }

        named("commonTest") {
            dependencies {
                implementation(kotlin("test"))
                implementation(libs.kotlinx.coroutines.test)
                implementation(libs.sage.testing.testSupport)
                implementation(libs.sage.common.settings.general)
                implementation(libs.sage.common.debug)
                implementation(projects.vgls.common.database.api)
            }
        }
    }
}
