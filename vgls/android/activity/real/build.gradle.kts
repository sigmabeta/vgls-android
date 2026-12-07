plugins {
    alias(libs.plugins.sage.compose.android)
    alias(libs.plugins.sage.android)
    alias(libs.plugins.sage.di)
}

dependencies {
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splash)

    implementation(projects.vgls.android.icons.real)
    implementation(projects.vgls.android.images.real)
    implementation(projects.vgls.android.nav.real)
    implementation(libs.sage.android.first.content)
    implementation(libs.sage.common.ui.composables)
    implementation(libs.sage.common.ui.perfCompose)
    implementation(libs.sage.android.ui.themes)
    implementation(projects.vgls.android.pdf.api)
    implementation(projects.vgls.android.scaffold.real)
    implementation(projects.vgls.android.ui.components.api)
    implementation(projects.vgls.android.ui.theme.api)

    // ThemeMode.darkOverride for the system bar icons.
    implementation(libs.sage.common.settings.general)

    // StringProvider type, handed to ProvideVglsRenderers at the Compose root.
    implementation(projects.vgls.common.strings.api)

    implementation(projects.vgls.common.versions.real)

    // MetroViewModelFactory (ActivityGraph) + LocalMetroViewModelFactory (setContent).
    implementation(libs.metrox.viewmodel)
    implementation(libs.metrox.viewmodel.compose)
}

android {
    namespace = "com.vgleadsheets.activity"
}
