plugins {
    alias(libs.plugins.sage.jvm)
}

// The benchmark build's API bindings: it says nothing is newer than the Fixture and serves no digest or
// sheet over the network. Kept out of the app's debug and release builds; only its benchmark variant
// depends on this module.
dependencies {
    api(projects.vgls.common.fixture.api)
    api(projects.vgls.common.network.api)
    implementation(libs.ktor.client.core)

    testImplementation(libs.junit4)
    testImplementation(libs.kotlinx.coroutines.core)
}
