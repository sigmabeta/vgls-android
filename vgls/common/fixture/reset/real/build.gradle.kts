plugins {
    alias(libs.plugins.sage.jvm)
}

// Puts a live user-content database back to the Fixture's rows without closing it. Used by the benchmark
// variant between iterations; the module itself holds nothing but the SQL.
dependencies {
    api(libs.room.runtime)
    implementation(libs.kotlinx.coroutines.core)

    testImplementation(projects.vgls.common.fixture.api)
    testImplementation(projects.vgls.common.fixture.database.real)
    testImplementation(projects.vgls.common.fixture.real)
    testImplementation(projects.vgls.android.database.real)
    testImplementation(libs.sqlite.bundled)
    testImplementation(libs.junit4)
}
