plugins {
    alias(libs.plugins.sage.jvm)
}

dependencies {
    api(projects.vgls.common.fixture.api)
    api(projects.vgls.common.fixture.real)
    implementation(projects.vgls.android.database.real)
    implementation(libs.room.runtime)
    implementation(libs.sqlite.bundled)
    implementation(libs.kotlinx.coroutines.core)

    testImplementation(libs.junit4)
    testImplementation(libs.pdfbox)
}

// Writes both Room databases and the manifest for the benchmark Fixture. The task classpath holds the
// generator and the Room entities/databases, so a content or schema change reruns it; nothing else is
// an input, and the outputs are cacheable.
val fixtureOutputDir = layout.buildDirectory.dir("fixture/databases")

val generateFixtureDatabases = tasks.register<JavaExec>("generateFixtureDatabases") {
    group = "verification"
    description = "Generates the Fixture's catalog and user-content databases and manifest."
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("com.vgleadsheets.fixture.real.GenerateFixtureDatabasesKt")
    args(fixtureOutputDir.get().asFile.absolutePath)
    outputs.dir(fixtureOutputDir)
    outputs.cacheIf { true }
}

// Consumers (the benchmark build's assets) wire this directory without knowing how it is produced.
val fixtureDatabases = configurations.create("fixtureDatabases") {
    isCanBeConsumed = true
    isCanBeResolved = false
}

artifacts {
    add(fixtureDatabases.name, fixtureOutputDir) {
        builtBy(generateFixtureDatabases)
    }
}

// Writes the sheet PDFs, cover and photo JPEGs and their index. Same inputs as the databases task: the
// classpath holds the generator, so a change to it (or to the PDF/image code) reruns this.
val fixtureFilesDir = layout.buildDirectory.dir("fixture/files")

val generateFixtureFiles = tasks.register<JavaExec>("generateFixtureFiles") {
    group = "verification"
    description = "Generates the Fixture's sheet PDFs and images, and the index of which request gets which file."
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("com.vgleadsheets.fixture.real.GenerateFixtureFilesKt")
    args(fixtureFilesDir.get().asFile.absolutePath)
    outputs.dir(fixtureFilesDir)
    outputs.cacheIf { true }
}

val fixtureFiles = configurations.create("fixtureFiles") {
    isCanBeConsumed = true
    isCanBeResolved = false
}

artifacts {
    add(fixtureFiles.name, fixtureFilesDir) {
        builtBy(generateFixtureFiles)
    }
}
