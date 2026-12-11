import java.util.Properties
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import javax.inject.Inject
import net.sigmabeta.sage.plugins.versioning.VersioningMode
import net.sigmabeta.sage.plugins.versioning.versioningMode

plugins {
    alias(libs.plugins.sage.android.app)
    alias(libs.plugins.sage.compose.android.app)
    alias(libs.plugins.sage.di)
    // Reads this build's versioning mode (`sageAppVersion`): a nightly build is a separate app, with
    // its own launcher label.
    alias(libs.plugins.sage.app.versioning)

    alias(libs.plugins.gradle.publisher)
//    alias(libs.plugins.licenses) //  No support for AGP 9 yet
}

if (checkShouldIncludeFirebase()) {
    apply(plugin = "com.google.firebase.firebase-perf")
    apply(plugin = "com.google.firebase.crashlytics")
    apply(plugin = "com.google.gms.google-services")
}

/** The build's versioning mode: a release, a nightly, or a dev build. */
val buildMode: VersioningMode = versioningMode()

// gradle-play-publisher is applied for every build, not only a publishing one: Promote to production
// runs its `promoteReleaseArtifact` task against the bundle Play already has, and a task missing from
// the build could not be run. The release workflow sets TRACK=beta; the default is beta too, so a
// hand-run upload never lands on production.
play {
    track.set(System.getenv("TRACK") ?: "beta")
    artifactDir.set(file("build/outputs/bundle/release/"))
}

// Copies one Fixture part into a directory the benchmark variant adds to its assets, under assetPath.
abstract class StageFixtureAssets : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val source: ConfigurableFileCollection

    @get:Input
    abstract val assetPath: Property<String>

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @get:Inject
    abstract val fileSystem: FileSystemOperations

    @TaskAction
    fun stage() {
        fileSystem.sync {
            from(source)
            into(outputDirectory.dir(assetPath))
        }
    }
}

// The Fixture's generated files, resolved from the modules that produce them. Only the benchmark variant
// bundles them (see androidComponents below), so debug and release never see them.
val fixtureDatabases = configurations.create("fixtureDatabases") {
    isCanBeConsumed = false
    isCanBeResolved = true
}

val fixtureFiles = configurations.create("fixtureFiles") {
    isCanBeConsumed = false
    isCanBeResolved = true
}

dependencies {
    fixtureDatabases(project(path = ":vgls:common:fixture:database:real", configuration = "fixtureDatabases"))
    fixtureFiles(project(path = ":vgls:common:fixture:database:real", configuration = "fixtureFiles"))
}

// Fixture part -> where it lands under the benchmark APK's assets. Adding a part is one entry here.
val benchmarkFixtureAssets = mapOf(
    "fixture/databases" to fixtureDatabases,
    "fixture/files" to fixtureFiles,
)

val stageBenchmarkFixtureAssets = benchmarkFixtureAssets.map { (assetPath, files) ->
    tasks.register<StageFixtureAssets>("stageBenchmark${assetPath.split('/').joinToString("") { it.replaceFirstChar(Char::uppercase) }}") {
        source.from(files)
        this.assetPath.set(assetPath)
        outputDirectory.set(layout.buildDirectory.dir("generated/benchmarkFixtureAssets/$assetPath"))
    }
}

androidComponents {
    onVariants(selector().withBuildType("benchmark")) { variant ->
        stageBenchmarkFixtureAssets.forEach { stage ->
            variant.sources.assets?.addGeneratedSourceDirectory(stage, StageFixtureAssets::outputDirectory)
        }
    }
}

/**
 * The commit time of HEAD in milliseconds, or null when git can't say (no `.git`, no git). A value source so that
 * only the task input that consumes it reads git, at execution time: the configuration cache never sees the commit.
 */
abstract class GitCommitTimeMs : ValueSource<Long, GitCommitTimeMs.Parameters> {
    interface Parameters : ValueSourceParameters {
        val repositoryRoot: DirectoryProperty
    }

    @get:Inject
    abstract val exec: ExecOperations

    override fun obtain(): Long? = try {
        val output = ByteArrayOutputStream()
        val result = exec.exec {
            workingDir = parameters.repositoryRoot.get().asFile
            commandLine("git", "log", "-1", "--format=%ct")
            standardOutput = output
            errorOutput = OutputStream.nullOutputStream()
            isIgnoreExitValue = true
        }
        if (result.exitValue == 0) output.toString().trim().toLongOrNull()?.times(1000L) else null
    } catch (_: Exception) {
        null
    }
}

/**
 * Writes `build-info.properties`, the build identity the app reads at runtime (see BuildInfoAsset). It is an asset
 * rather than a BuildConfig field so that a new commit or branch changes only what gets packaged: the Kotlin
 * compile, R8 and lint keep their up-to-date and build-cache results. Keys are written sorted with no timestamp
 * comment, so the same inputs give the same bytes.
 */
@CacheableTask
abstract class GenerateBuildInfoAsset : DefaultTask() {
    @get:Input
    @get:Optional
    abstract val buildTimeMs: Property<Long>

    @get:Input
    abstract val buildBranch: Property<String>

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        val values = sortedMapOf("buildBranch" to buildBranch.get())
        buildTimeMs.orNull?.let { values["buildTimeMs"] = it.toString() }
        val text = values.entries.joinToString(separator = "") { (key, value) -> "$key=${escapeProperty(value)}\n" }
        val target = outputDirectory.file("build-info.properties").get().asFile
        target.parentFile.mkdirs()
        target.writeText(text, Charsets.ISO_8859_1)
    }

    private fun escapeProperty(value: String): String = buildString {
        value.forEach { char ->
            when {
                char == '\\' -> append("\\\\")
                char == '\n' -> append("\\n")
                char == '\r' -> append("\\r")
                char.code in 0x20..0x7e -> append(char)
                else -> append("\\u%04x".format(char.code))
            }
        }
    }
}

/**
 * The app's own `com.vgleadsheets.BuildConfig`, in place of AGP's: AGP's also holds VERSION_NAME and VERSION_CODE,
 * which change with every commit in release builds and would make every compile after a commit a cache miss. Only
 * values fixed per variant belong here; the version is read from the installed package at runtime.
 */
@CacheableTask
abstract class GenerateBuildConfig : DefaultTask() {
    @get:Input
    abstract val debug: Property<Boolean>

    @get:Input
    abstract val benchmark: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val vgmMetadataUrl: Property<String>

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        val url = vgmMetadataUrl.orNull
            ?.let { "\"" + it.replace("\\", "\\\\").replace("\"", "\\\"") + "\"" }
            ?: "null"
        val source =
            """
            |package com.vgleadsheets;
            |
            |/** Generated by the app module's build script; do not edit. Fixed per variant, never per commit. */
            |public final class BuildConfig {
            |  private BuildConfig() {}
            |
            |  public static final boolean DEBUG = ${debug.get()};
            |  public static final boolean BENCHMARK = ${benchmark.get()};
            |  /** The vgm-metadata server for IGDB cover art; null turns the pull off. */
            |  public static final String VGM_METADATA_URL = $url;
            |}
            """.trimMargin()
        val target = outputDirectory.file("com/vgleadsheets/BuildConfig.java").get().asFile
        target.parentFile.mkdirs()
        target.writeText(source)
    }
}

/** What the build info names as the branch when it has none: debug builds, and builds outside CI. */
val unknownBuildBranch = "Unknown"

/**
 * The branch a CI build is for: `SAGE_BRANCH` (which a workflow running on another workflow's behalf sets, where
 * GITHUB_REF_NAME names the default branch rather than the one being built), else GITHUB_REF_NAME; "Unknown" for
 * local builds. The same variables, in the same order, as SAGE's versioning reads for the version code's branch
 * digit, so the build info names the branch that digit describes. Lazy: only the build info task reads it, at
 * execution time.
 */
val ciBranch: Provider<String> = listOf("SAGE_BRANCH", "GITHUB_REF_NAME")
    .map { name -> providers.environmentVariable(name).map { value -> value.takeIf(String::isNotBlank) } }
    .reduce { first, second -> first.orElse(second) }
    .orElse(unknownBuildBranch)

val commitTimeMs: Provider<Long> = providers.of(GitCommitTimeMs::class) {
    parameters.repositoryRoot.set(rootProject.layout.projectDirectory)
}

// Read once while configuring, as before: it comes from local.properties or the environment, not from git, so it
// does not change between commits.
val metadataUrl: String? = vgmMetadataUrl()

androidComponents {
    onVariants { variant ->
        val suffix = variant.name.replaceFirstChar(Char::uppercase)
        // Debug builds carry no build time and an unknown branch, so they never depend on the commit or the CI
        // branch; release and benchmark (release-shaped) carry the commit time and the CI branch.
        val identifies = variant.buildType != "debug"

        val buildInfo = tasks.register<GenerateBuildInfoAsset>("generate${suffix}BuildInfoAsset") {
            if (identifies) {
                buildTimeMs.set(commitTimeMs)
                buildBranch.set(ciBranch)
            } else {
                buildTimeMs.set(0L)
                buildBranch.set(unknownBuildBranch)
            }
            outputDirectory.set(layout.buildDirectory.dir("generated/buildInfoAsset/${variant.name}"))
        }
        variant.sources.assets?.addGeneratedSourceDirectory(buildInfo, GenerateBuildInfoAsset::outputDirectory)

        val buildConfig = tasks.register<GenerateBuildConfig>("generate${suffix}AppBuildConfig") {
            debug.set(variant.debuggable)
            benchmark.set(variant.buildType == "benchmark")
            vgmMetadataUrl.set(metadataUrl)
            outputDirectory.set(layout.buildDirectory.dir("generated/appBuildConfig/${variant.name}"))
        }
        variant.sources.java?.addGeneratedSourceDirectory(buildConfig, GenerateBuildConfig::outputDirectory)
    }
}

// A nightly is a separate app: SAGE appends `.nightly` to the release variant's application id, so it
// installs beside the release instead of over it, and this puts a label of its own on the launcher.
androidComponents {
    onVariants(selector().withBuildType("release")) { variant ->
        if (sageAppVersion.nightly.get()) {
            variant.manifestPlaceholders.put("appLabel", "VGLeadSheets Nightly")
        }
    }
}

// What the shared app plugins leave to the module: the test fork count and the Compose compiler's
// stability config and reports. Warnings-as-errors comes from sage.android.app.
tasks.withType<Test>().configureEach {
    maxParallelForks = (Runtime.getRuntime().availableProcessors() / 3).coerceAtLeast(1)
}

composeCompiler {
    stabilityConfigurationFiles.add(rootProject.layout.projectDirectory.file("compose-stability.conf"))
    reportsDestination.set(layout.buildDirectory.dir("compose_compiler/reports"))
    metricsDestination.set(layout.buildDirectory.dir("compose_compiler/metrics"))
}

android {
    namespace = "com.vgleadsheets"

    defaultConfig {
        applicationId = "com.vgleadsheets"
        // The launcher label: `@string/app_name`, or this app's nightly name (set below). A nightly is
        // a separate app, so it says so on the launcher rather than reading as the release.
        manifestPlaceholders["appLabel"] = "@string/app_name"
    }

    signingConfigs {
        // Upload-key signing. The keystore is committed (vgls-upload.jks), so only the alias and the
        // passwords are secrets, and blank counts as unset: GitHub Actions maps an undefined secret to
        // an empty string, and signing with one could only fail. A dev build without them falls back
        // to the committed development keystore so a local release build installs; a release or
        // nightly build without them fails its signing check (checkReleaseSigningForRelease below).
        val uploadKey = providers.environmentVariable("UPLOAD_KEY")
        val uploadKeyPass = providers.environmentVariable("UPLOAD_KEYPASS")
        val signRelease = !uploadKey.orNull.isNullOrBlank() && !uploadKeyPass.orNull.isNullOrBlank()

        create("release") {
            if (signRelease) {
                keyAlias = uploadKey.get()
                keyPassword = uploadKeyPass.get()
                storeFile = file("vgls-upload.jks")
                storePassword = uploadKeyPass.get()
            } else {
                keyAlias = "vgls-development"
                keyPassword = "vgls-development"
                storeFile = file("vgls-development.jks")
                storePassword = "vgls-development"
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"

            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }

        release {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }

        // Release-shaped (R8, resource shrinking) so numbers describe production code, but debug-signed so it
        // installs anywhere, and profileable (see src/benchmark/AndroidManifest.xml) rather than debuggable.
        // Declared after release: initWith copies release's settings as configured at this point.
        create("benchmark") {
            initWith(getByName("release"))
            applicationIdSuffix = ".benchmark"
            isDebuggable = false
            signingConfig = signingConfigs.getByName("debug")
            // Library modules only define debug and release.
            matchingFallbacks += listOf("release")
            // Only this build reports first content (reportFullyDrawn) for the startup macrobenchmark: its
            // BuildConfig.BENCHMARK is true (see GenerateBuildConfig).
        }
    }

    compileOptions {
        // Kept on, as the old build-logic had it (see the coreLibraryDesugaring dependency).
        isCoreLibraryDesugaringEnabled = true
    }

    testOptions {
        animationsDisabled = true
    }

    lint {
        checkDependencies = true
        ignoreTestSources = true
        checkReleaseBuilds = false
    }

    buildFeatures {
        // The app generates its own BuildConfig without the per-commit version fields; see GenerateBuildConfig.
        buildConfig = false
    }

    // Which perf backend the app wires is decided by whether Firebase is included, NOT by build type.
    // Firebase needs google-services.json (the google-services plugin fails without it), so its presence
    // is the gate — see checkShouldIncludeFirebase(). Add exactly one PerfBackendModule source dir to
    // src/main so a release build with no google-services.json (local, or CI checks) compiles against the
    // Noop backend and pulls no Firebase, instead of failing on unresolved Firebase references.
    //
    // The benchmark variant never includes Firebase, even when google-services.json is present, so the
    // seam is per build type rather than in src/main: debug/release take the Firebase dir only when the
    // file exists, benchmark always takes the Noop one.
    sourceSets {
        listOf("debug", "release").forEach { buildType ->
            getByName(buildType).java.directories.add(
                if (checkShouldIncludeFirebase()) "src/firebase/java" else "src/noFirebase/java"
            )
            // The shipping builds take the real clock, APIs and HTTP clients; src/benchmark holds the Fixture
            // twins of these, and nothing from it may reach debug or release.
            getByName(buildType).java.directories.add("src/nonBenchmark/java")
            getByName(buildType).kotlin.directories.add("src/nonBenchmark/java")
        }
        getByName("benchmark").java.directories.add("src/noFirebase/java")
    }
}

// The Firebase Gradle plugins act on every variant, and google-services fails on an application ID it
// has no client for (the benchmark suffix), so switch them off for the benchmark variant.
if (checkShouldIncludeFirebase()) {
    // The Perf plugin also rewrites bytecode (OkHttp call sites in Coil etc.) to call Firebase classes the
    // benchmark variant doesn't have, which R8 then reports as missing. The plugin's per-build-type
    // extension isn't on the script classpath, so it is reached reflectively.
    android.buildTypes.getByName("benchmark").let { benchmark ->
        val perf = (benchmark as ExtensionAware).extensions.getByName("FirebasePerformance")
        perf.javaClass.getMethod("setInstrumentationEnabled", Boolean::class.javaPrimitiveType).invoke(perf, false)
    }

    tasks.configureEach {
        if (name.contains("Benchmark") && (name.contains("GoogleServices") || name.contains("Crashlytics"))) {
            enabled = false
        }
    }
}

dependencies {
    coreLibraryDesugaring(libs.android.desugarJdkLibs)

    // Compose, which the shared compose app plugin leaves to the module.
    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.runtime.tracing)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.sage.common.time)
    implementation(libs.kotlinx.datetime)
    // DI dependencies
    implementation(projects.vgls.common.appcomm.real)
    implementation(libs.sage.android.connectivity)
    implementation(libs.sage.android.coroutines)
    implementation(libs.sage.common.viewmodel.factory)
    implementation(projects.vgls.common.conversion.di)
    implementation(projects.vgls.common.database.di)
    implementation(projects.vgls.common.images.real)
    implementation(libs.sage.common.images.coil)
    implementation(libs.sage.android.logging)
    implementation(projects.vgls.android.offline.real)
    implementation(projects.vgls.common.pdf.real)
    implementation(projects.vgls.common.repository.di)
    implementation(libs.sage.android.resources)
    implementation(projects.vgls.android.storage.common.di)
    implementation(projects.vgls.common.ui.components.api)
    implementation(projects.vgls.common.ui.theme.api)
    implementation(projects.vgls.common.strings.api)
    implementation(libs.sage.android.ui.strings)
    // SAGE's global perf-measurement flag; VglsApplication sets it for debug builds only.
    implementation(libs.sage.common.ui.perfCompose)

    implementation(libs.sage.common.appinfo)
    implementation(projects.vgls.common.downloader.api)
    implementation(projects.vgls.common.downloader.real)
    implementation(projects.vgls.common.downloader.fake)
    implementation(libs.sage.common.debug)
    implementation(libs.sage.common.events)
    implementation(projects.vgls.common.network.api)
    implementation(projects.vgls.common.network.real)
    implementation(projects.vgls.common.network.fake)
    implementation(projects.vgls.common.offline.real)
    implementation(projects.vgls.common.environment.api)
    implementation(projects.vgls.common.settings.display.real)
    implementation(projects.vgls.common.urlinfo.real)
    implementation(projects.vgls.common.versions.real)
    // End DI dependencies

    implementation(projects.vgls.android.icons.real)
    implementation(projects.features.all.di)

    // Metro DI: the app owns VglsAppGraph (implements ActivityGraph from :vgls:android:activity),
    // instantiates WakeLockManagerImpl, and needs the metrox ViewModelGraph/factory types.
    implementation(projects.vgls.android.activity.real)
    implementation(projects.vgls.android.wakelocks.di)
    implementation(libs.metrox.viewmodel)

    // Metro aggregates @ContributesIntoMap ViewModels only from modules on the app graph's COMPILE
    // classpath. These VM-owning modules otherwise reach :app only via implementation-transitive deps
    // (so their contribution hints are invisible), which left their VMs out of the metroViewModel map
    // and crashed at runtime. Declare them directly, one per VM-owning module.
    implementation(projects.vgls.common.nav.real)
    implementation(projects.vgls.common.scaffold.real)
    implementation(projects.vgls.common.licenses.real)
    implementation(projects.vgls.common.viewmodel.base.real)
    implementation(projects.features.topbar.real)
    implementation(projects.features.navbar.real)
    // WorkManager: VglsApplication provides a Configuration + VglsWorkerFactory (formerly via hilt-work).
    implementation(libs.androidx.work.manager)

    implementation(libs.androidx.window.manager)
    // Ktor HTTP client (replaces retrofit/okhttp/moshi). Engine + logging have no catalog alias.
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.logging)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)

    val shouldIncludeFirebase = checkShouldIncludeFirebase()
    logger.quiet("Including firebase: $shouldIncludeFirebase")
    // The benchmark variant always takes the no-Firebase set, so it is measured without the SDKs' startup
    // work and needs no google-services client for its application ID.
    if (shouldIncludeFirebase) {
        listOf("debug", "release").forEach { buildType ->
            // Analytics must be in this module, or else contentprovider init doesn"t happen
            add("${buildType}Implementation", libs.firebase.analytics)
            add("${buildType}Implementation", libs.firebase.crashlytics)

            add("${buildType}Implementation", libs.sage.android.firebase)
            add("${buildType}Implementation", libs.sage.android.analytics)
            add("${buildType}Implementation", projects.vgls.android.analytics.di)
        }
        add("benchmarkImplementation", libs.sage.common.perf)
        add("benchmarkImplementation", projects.vgls.common.analytics.fake)
    } else {
        implementation(libs.sage.common.perf)
        implementation(projects.vgls.common.analytics.fake)
    }

    // The Fixture, its restore code and its API stand-ins exist only in the benchmark variant.
    add("benchmarkImplementation", projects.vgls.common.fixture.api)
    add("benchmarkImplementation", projects.vgls.common.fixture.real)
    add("benchmarkImplementation", projects.vgls.common.fixture.fake)
    add("benchmarkImplementation", libs.support.sqlite)
    add("benchmarkImplementation", projects.vgls.common.fixture.reset.real)
    add("benchmarkImplementation", projects.vgls.common.database.real)
    add("benchmarkImplementation", libs.room.runtime)
    add("benchmarkImplementation", libs.kotlinx.coroutines.core)

    // Memory leak detection (Uncomment to enable)
    // debugImplementation(LeakCanary.library)

    // Junit libs
    testImplementation(libs.junit4)

    // UI tests: the specs run on the desktop and on a device from :vgls:common:uitest, over a Metro test graph.
}

// google-services.json is a gitignored secret; when absent, Firebase is left out entirely (deps,
// plugins, and the perf backend — see the src/main sourceSets wiring above). Resolved against this
// module's directory: a bare relative File resolves against the daemon's, which the configuration cache
// then tracks as the wrong path.
fun checkShouldIncludeFirebase(): Boolean = file("google-services.json").exists()

/**
 * The vgm-metadata server root, from `vgm.metadata.url` in local.properties, a `-Pvgm.metadata.url`
 * Gradle property, or the VGM_METADATA_URL env var (in that order); null if none is set.
 */
fun vgmMetadataUrl(): String? {
    val localProperties = Properties().apply {
        rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use(::load)
    }
    return (
        localProperties.getProperty("vgm.metadata.url") ?: findProperty("vgm.metadata.url") as String?
        ?: System.getenv("VGM_METADATA_URL")
    )
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
}

// A release or nightly build is distributed, so its release variant must be signed with the upload key:
// when UPLOAD_KEY/UPLOAD_KEYPASS are missing, building the variant fails here with a message that names
// them, rather than shipping a development-signed APK. The variant's `preReleaseBuild` depends on the
// task, so only a build that builds the variant runs it, and it reads the variables when it runs.
val checkReleaseSigning = tasks.register("checkReleaseSigningForRelease", CheckReleaseSigning::class.java) {
    group = "verification"
    description = "Fails a release or nightly build of the release variant when the signing secrets are missing."
    mode.set(
        when (buildMode) {
            VersioningMode.Dev -> "dev"
            VersioningMode.Release -> "release"
            is VersioningMode.Nightly -> "nightly"
        },
    )
    keystorePath.set(layout.projectDirectory.file("vgls-upload.jks").asFile.absolutePath)
    keyAlias.set(providers.environmentVariable("UPLOAD_KEY").orElse(""))
    keyPassword.set(providers.environmentVariable("UPLOAD_KEYPASS").orElse(""))
}
tasks.matching { it.name == "preReleaseBuild" }.configureEach { dependsOn(checkReleaseSigning) }

abstract class CheckReleaseSigning : DefaultTask() {
    /** The build's versioning mode; a dev build signs nothing for distribution. */
    @get:Input
    abstract val mode: Property<String>

    /** Where the upload keystore is, for the message. */
    @get:Input
    abstract val keystorePath: Property<String>

    @get:Input
    abstract val keyAlias: Property<String>

    @get:Input
    abstract val keyPassword: Property<String>

    @TaskAction
    fun check() {
        // A dev build is not distributed: it ships development-signed, as before.
        if (mode.get() == "dev") return
        val missing = listOfNotNull(
            "UPLOAD_KEY".takeIf { keyAlias.get().isBlank() },
            "UPLOAD_KEYPASS".takeIf { keyPassword.get().isBlank() },
        )
        check(missing.isEmpty()) {
            "This is a ${mode.get()} build, so the release APK is signed with the upload key, and " +
                "${missing.joinToString(" and ")} ${if (missing.size == 1) "is" else "are"} not set. " +
                "Set ${if (missing.size == 1) "it" else "them"} for the build. The keystore is " +
                "${keystorePath.get()}."
        }
    }
}
