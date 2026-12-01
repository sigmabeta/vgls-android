import java.util.Properties
import com.android.build.api.dsl.ApplicationBuildType
import javax.inject.Inject

plugins {
    alias(libs.plugins.vgls.android.app)
    alias(libs.plugins.vgls.compose.android.app)
    alias(libs.plugins.sage.di)

    alias(libs.plugins.git.version)
    alias(libs.plugins.gradle.publisher)
//    alias(libs.plugins.licenses) //  No support for AGP 9 yet
}

if (checkShouldIncludeFirebase()) {
    apply(plugin = "com.google.firebase.firebase-perf")
    apply(plugin = "com.google.firebase.crashlytics")
    apply(plugin = "com.google.gms.google-services")
}

val googlePlayTrack = System.getenv("TRACK")
if (googlePlayTrack != null) {
    apply(plugin = "com.github.triplet.play")

    play {
        track.set(googlePlayTrack)
        artifactDir.set(file("build/outputs/bundle/release/"))
    }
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
val fixtureDatabases by configurations.creating {
    isCanBeConsumed = false
    isCanBeResolved = true
}

val fixtureFiles by configurations.creating {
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

android {
    namespace = "com.vgleadsheets"

    defaultConfig {
        applicationId = "com.vgleadsheets"

        versionCode = 1
        versionName = "debug"

        testInstrumentationRunner = "com.vgleadsheets.VglsTestRunner"

        // The vgm-metadata server for IGDB cover art; null turns the pull off. See vgmMetadataUrl().
        val metadataUrl = vgmMetadataUrl()
        buildConfigField("String", "VGM_METADATA_URL", if (metadataUrl == null) "null" else "\"$metadataUrl\"")
    }

    signingConfigs {
        signingConfigs {
            val decodedPass = System.getenv("UPLOAD_KEYPASS")

            if (decodedPass != null) {
                create("release") {
                    keyAlias = System.getenv("UPLOAD_KEY")
                    keyPassword = decodedPass
                    storeFile = file("vgls-upload.jks")
                    storePassword = decodedPass
                }
            } else {
                create("release") {
                    keyAlias = "vgls-development"
                    keyPassword = "vgls-development"
                    storeFile = file("vgls-development.jks")
                    storePassword = "vgls-development"
                }
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"

            addTimeToBuildConfig(butActuallyThough = false)
            addBranchNameToBuildConfig(butActuallyThough = false)

            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }

        release {
            addTimeToBuildConfig(butActuallyThough = true)
            addBranchNameToBuildConfig(butActuallyThough = true)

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
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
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
        buildConfig = true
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
    implementation(libs.sage.common.time)
    implementation(libs.kotlinx.datetime)
    // DI dependencies
    implementation(projects.vgls.common.appcomm.real)
    implementation(libs.sage.android.connectivity)
    implementation(libs.sage.android.coroutines)
    implementation(projects.vgls.android.conversion.di)
    implementation(projects.vgls.android.database.di)
    implementation(projects.vgls.android.images.real)
    implementation(libs.sage.android.logging)
    implementation(projects.vgls.android.offline.real)
    implementation(projects.vgls.android.pdf.real)
    implementation(projects.vgls.android.repository.di)
    implementation(libs.sage.android.resources)
    implementation(projects.vgls.android.storage.common.di)
    implementation(projects.vgls.android.ui.components.api)
    implementation(projects.vgls.android.ui.theme.api)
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
    implementation(projects.vgls.android.nav.real)
    implementation(projects.vgls.android.scaffold.real)
    implementation(projects.vgls.android.licenses.real)
    implementation(projects.vgls.android.viewmodel.real)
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
    add("benchmarkImplementation", projects.vgls.android.database.real)
    add("benchmarkImplementation", libs.room.runtime)
    add("benchmarkImplementation", libs.kotlinx.coroutines.core)

    // Memory leak detection (Uncomment to enable)
    // debugImplementation(LeakCanary.library)

    // Junit libs
    testImplementation(libs.junit4)

    // UI Testing
    debugImplementation(libs.androidx.compose.ui.testing.manifest)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.rules)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.compose.ui.testing)
    // TODO(metro): androidTest DI (FakeApiModule/FakeImageLoaderBuilderModule) still uses Hilt
    //  @TestInstallIn — migrate to a Metro test graph before re-enabling connected tests.
}

appVersioning {
    releaseBuildOnly.set(true)

    overrideVersionCode { gitTag, providers, _ ->
        println("Generating version code. Git tag: ${gitTag.rawTagName}")
        val tagSegments = gitTag.rawTagName.split('.')

        val major = tagSegments[0].toInt()
        val minor = tagSegments[1].toInt()
        // Drop any pre-release suffix ("0-alpha" -> 0); the version name still carries the full tag.
        val patch = tagSegments[2].substringBefore('-').toInt()

        // Count commits since the FIRST tag naming this major.minor.patch, not since the latest tag.
        // A pre-release tag (2.2.0-beta01 created after 2.2.0-alpha) resets commitsSinceLatestTag,
        // which made the version code go BACKWARDS (…alpha+33 -> …beta01+2) and Play rejected the
        // upload with 403 "does not allow any existing users to upgrade". Counting from the start of
        // the version line keeps the code monotonic across pre-release tags; a patch bump (+10_000)
        // still outweighs the entire commit component (at most 99 * 100 = 9_900).
        val linePrefix = "$major.$minor.$patch"
        val lineStartTag = providers.exec {
            commandLine(
                "git",
                "tag",
                "--merged",
                "HEAD",
                "--sort=creatordate",
                "--list",
                linePrefix,
                "$linePrefix-*"
            )
        }.standardOutput.asText.get().lines().firstOrNull { it.isNotBlank() }

        val commits = if (lineStartTag == null) {
            gitTag.commitsSinceLatestTag
        } else {
            providers.exec {
                commandLine("git", "rev-list", "--count", "$lineStartTag..HEAD")
            }.standardOutput.asText.get().trim().toInt()
        }

        val platType = 1 // replace with when statement if we ever support more than just mobile

        val branch = when (CiEnv.branch()) {
            "release" -> 9
            "beta" -> 8
            else -> 7
        }

        Versions.verifyRequirements("Major", major, Int.MAX_VALUE)
        Versions.verifyRequirements("Minor", minor, Versions.MAX_MINOR_VERSIONS)
        Versions.verifyRequirements("Patch", patch, Versions.MAX_PATCH_VERSIONS)
        Versions.verifyRequirements("Commit count", commits, Versions.MAX_COMMITS)
        Versions.verifyRequirements("Platform type", platType, Versions.MAX_PLAT_TYPES)
        Versions.verifyRequirements("Branch", branch, Versions.MAX_BRANCHES)

        major * Versions.MAJOR +
            minor * Versions.MINOR +
            patch * Versions.PATCH +
            commits * Versions.COMMIT +
            platType * Versions.PLAT_TYPE +
            branch * Versions.BRANCH
    }

    overrideVersionName { gitTag, _, _ ->
        val commits = gitTag.commitsSinceLatestTag
        "${gitTag.rawTagName}.$commits"
    }
}

// google-services.json is a gitignored secret; when absent, Firebase is left out entirely (deps,
// plugins, and the perf backend — see the src/main sourceSets wiring above). The path is resolved
// against Gradle's working dir (the root project), so it points at the app module explicitly.
fun checkShouldIncludeFirebase(): Boolean = File("apps/android/google-services.json").exists()

/**
 * The branch a CI build is for: `VGLS_BRANCH` (set by the GitHub release workflow, where
 * GITHUB_REF_NAME names the default branch rather than the one being built), else
 * GITHUB_REF_NAME, else the legacy CircleCI variable. Null for local builds.
 *
 * An object, not a top-level function: the version-code lambda calls it, and a script-level
 * function would make that lambda capture the whole build script, which Gradle can't serialize.
 */
object CiEnv {
    fun branch(): String? = listOf("VGLS_BRANCH", "GITHUB_REF_NAME", "CIRCLE_BRANCH")
        .firstNotNullOfOrNull { name -> System.getenv(name)?.takeIf { it.isNotBlank() } }
}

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

fun ApplicationBuildType.addTimeToBuildConfig(butActuallyThough: Boolean) {
    val timeMs = if (butActuallyThough) {
        System.currentTimeMillis()
    } else {
        0L
    }

    buildConfigField("Long", "BUILD_TIME", "${timeMs}L")
}

fun ApplicationBuildType.addBranchNameToBuildConfig(butActuallyThough: Boolean) {
    val unknown = "Unknown"
    val branchEnvVariable = CiEnv.branch()

    val branchName = when {
        !butActuallyThough -> unknown
        branchEnvVariable.isNullOrEmpty() -> unknown
        else -> branchEnvVariable
    }

    buildConfigField("String", "BUILD_BRANCH", "\"$branchName\"")
}

object Versions {
    const val MAX_MINOR_VERSIONS = 10
    const val MAX_PATCH_VERSIONS = 100
    const val MAX_PLAT_TYPES = 10
    const val MAX_COMMITS = 100
    const val MAX_BRANCHES = 10

    const val MAJOR = 10_000_000
    const val MINOR = MAJOR / MAX_MINOR_VERSIONS
    const val PATCH = MINOR / MAX_PATCH_VERSIONS

    const val COMMIT = PATCH / MAX_COMMITS
    const val PLAT_TYPE = COMMIT / MAX_PLAT_TYPES
    const val BRANCH = PLAT_TYPE / MAX_BRANCHES

    fun verifyRequirements(type: String, actual: Int, max: Int) {
        require(actual < max) { "$type value $actual is equal to or greater than maximum $max." }

        println("Version component $type: $actual")
    }
}
