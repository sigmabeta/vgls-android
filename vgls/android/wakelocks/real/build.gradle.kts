plugins {
    alias(libs.plugins.sage.android)
}

android {
    namespace = "com.vgleadsheets.wakelocks.real"
}

dependencies {
    api(projects.vgls.common.wakelocks.api)
    implementation(libs.androidx.activity)
    implementation(projects.vgls.common.strings.api)
    implementation(libs.sage.common.appcomm)
    implementation(libs.sage.common.coroutines)
    implementation(libs.sage.common.ui.strings)

    testImplementation(kotlin("test-junit"))
    testImplementation(libs.junit4)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.sage.testing.testSupport)
}
