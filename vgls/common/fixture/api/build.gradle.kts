plugins {
    alias(libs.plugins.sage.jvm)
}

// The Fixture's logical content (no database or Android types): generated from a seed in model terms,
// so the benchmark app and the file generator can both read it without depending on Room.
dependencies {
    testImplementation(libs.junit4)
}
