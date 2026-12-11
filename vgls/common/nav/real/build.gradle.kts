plugins {
    alias(libs.plugins.sage.kmp)
    alias(libs.plugins.sage.compose.kmp)
    alias(libs.plugins.metro)
}

kotlin {
    android {
        namespace = "com.vgleadsheets.nav"
    }

    sourceSets {
        named("commonMain") {
            dependencies {
                api(libs.voyager.navigator)
                api(projects.vgls.common.viewmodel.base.real)
                api(projects.vgls.common.appcomm.api)
                api(libs.sage.common.appinfo)
                api(projects.vgls.common.nav.api)
                implementation(libs.metrox.viewmodel)
                implementation(libs.sage.common.coroutines)
                implementation(projects.vgls.common.model.api)
                implementation(projects.vgls.common.notif.api)
                implementation(libs.sage.common.settings.general)
                implementation(projects.vgls.common.strings.api)
                implementation(libs.sage.common.di)
                implementation(libs.sage.common.ui.composables)
            }
        }
    }
}
