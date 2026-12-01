plugins {
    alias(libs.plugins.sage.jvm)
}

// The Fixture's logical content (no database or Android types): generated from a seed in model terms,
// so the benchmark app and the file generator can both read it without depending on Room.
dependencies {
    testImplementation(libs.junit4)
    // The desktop app's own PDF reader, as an independent check that the generated sheets are valid.
    testImplementation(libs.pdfbox)
}
