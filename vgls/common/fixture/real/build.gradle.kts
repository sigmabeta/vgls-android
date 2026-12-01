plugins {
    alias(libs.plugins.sage.jvm)
}

dependencies {
    api(projects.vgls.common.fixture.api)
    implementation(projects.vgls.android.database.real)
    implementation(libs.room.runtime)
    implementation(libs.sqlite.bundled)
    implementation(libs.kotlinx.coroutines.core)

    testImplementation(libs.junit4)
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
val fixtureDatabases by configurations.creating {
    isCanBeConsumed = true
    isCanBeResolved = false
}

artifacts {
    add(fixtureDatabases.name, fixtureOutputDir) {
        builtBy(generateFixtureDatabases)
    }
}
