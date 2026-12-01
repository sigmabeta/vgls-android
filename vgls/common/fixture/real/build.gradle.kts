plugins {
    alias(libs.plugins.sage.jvm)
}

// The Fixture's content and its host-side machinery: the generator, the sheet PDFs and images, the hash,
// the restorer and the once-only reporter. Generated from a seed in model terms, so neither Room nor
// Android is involved.
dependencies {
    api(projects.vgls.common.fixture.api)

    testImplementation(libs.junit4)
    // The desktop app's own PDF reader, as an independent check that the generated sheets are valid.
    testImplementation(libs.pdfbox)
}
