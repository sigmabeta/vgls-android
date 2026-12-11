plugins {
    alias(libs.plugins.sage.kmp)
    alias(libs.plugins.sage.compose.kmp)
    // Compose resources convention — the `Res.font.*` codegen over the .otf under
    // `src/commonMain/composeResources/font/`, shared by Android + desktop.
    alias(libs.plugins.sage.compose.resources)
}

// The brand face (MuseJazz) as a Compose Multiplatform font resource, so BOTH Android and desktop
// load the same .otf via the generated `Res.font.*` accessors (replaces the old android-only
// R.font + a FontFamily.Default desktop stub).
kotlin {
    android {
        namespace = "com.vgleadsheets.ui.fonts.real"
    }

    sourceSets {
        named("commonMain") {
            dependencies {
                api(libs.jetbrains.compose.resources)
            }
        }
    }
}

sageComposeResources {
    resourcePackage("com.vgleadsheets.ui.fonts.real.generated.resources")
}
