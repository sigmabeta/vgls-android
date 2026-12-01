plugins {
    alias(libs.plugins.sage.jvm)
}

// The Fixture's constants and value types (no database, Android or generator code): what the benchmark
// app, the benchmark module and the generator all agree on, readable without depending on Room.
dependencies {
    testImplementation(libs.junit4)
}
