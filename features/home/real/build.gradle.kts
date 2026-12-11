plugins {
    alias(libs.plugins.sage.kmp)
    alias(libs.plugins.metro)
}

kotlin {
    android {
        namespace = "com.vgleadsheets.remaster.home"
    }

    sourceSets {
        named("commonMain") {
            dependencies {
                api(projects.vgls.common.analytics.api)
                implementation(projects.vgls.common.appcomm.real)
                implementation(libs.sage.common.list)
                api(projects.vgls.common.viewmodel.real)
                implementation(libs.metrox.viewmodel)
                implementation(projects.vgls.common.offline.real)
                implementation(libs.sage.common.pdf)
                implementation(projects.vgls.common.repository.real)
                implementation(libs.sage.common.time)
                implementation(libs.sage.common.ui.components)
                implementation(projects.vgls.common.strings.api)
                implementation(projects.vgls.common.nav.api)
                implementation(libs.sage.common.di)
            }
        }
        named("jvmTest") {
            dependencies {
                implementation(projects.vgls.common.testing)
                implementation(libs.junit4)
                implementation(libs.sage.testing.testSupport)
                implementation(libs.kotlinx.coroutines.core)
                implementation(projects.vgls.common.database.api)
                implementation(projects.vgls.common.model.api)
            }
        }
        // HomeViewModel + the MostPlays*/Notif home modules stay here.
        named("jvmSharedMain") {
            dependencies {
                implementation(projects.vgls.common.notif.api)
            }
        }
    }
}
