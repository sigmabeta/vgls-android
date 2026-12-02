plugins {
    alias(libs.plugins.ksp)
    alias(libs.plugins.sage.screenshot)
}

dependencies {
    implementation(projects.features.all.di)
    implementation(projects.features.navbar.real)
    implementation(projects.features.topbar.real)

    implementation(projects.vgls.common.model.api)
    implementation(libs.kotlinx.datetime)
    implementation(libs.sage.common.ui.components)
    implementation(libs.coil.kt.compose)

    implementation(projects.vgls.android.bitmaps.real)
    implementation(projects.vgls.android.images.real)
    implementation(projects.vgls.android.pdf.real)
    implementation(libs.sage.common.ui.perfCompose)
    implementation(projects.vgls.android.scaffold.real)
    implementation(projects.vgls.android.ui.components.api)
    implementation(libs.sage.common.ui.composables)
    implementation(libs.sage.common.ui.iconsReal)
    implementation(libs.sage.common.ui.listScreens)
    implementation(projects.vgls.common.strings.api)
    implementation(libs.sage.android.ui.strings)
    implementation(projects.vgls.android.ui.theme.api)
    implementation(libs.sage.testing.screenshotHarness)
}

// The strings and the MuseJazz font go onto the Paparazzi classpath through each module's
// composeResourcesElements, which the plugin wires.
sageScreenshot {
    resources(":vgls:common:strings:api", ":vgls:android:ui:fonts:real")
}
