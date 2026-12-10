import org.jetbrains.compose.resources.ResourcesExtension

plugins {
    alias(libs.plugins.sage.kmp)
    alias(libs.plugins.sage.compose.kmp)
    // The sheet renderers' Compose UI tests: one spec, run on the JVM host and mirrored onto a device.
    alias(libs.plugins.sage.compose.uitest)
    // composeResources for the blank-staff placeholder drawable used by PreviewSheet.
    alias(libs.plugins.compose.multiplatform)
}

kotlin {
    android {
        namespace = "com.vgleadsheets.ui.components"
        // composeResources (drawable) + the androidMain manifest theme need R/resource processing,
        // which AGP9's KMP android library defaults OFF.
        androidResources {
            enable = true
        }
    }

    sourceSets {
        named("commonMain") {
            dependencies {
                api(libs.sage.common.ui.components)
                implementation(projects.vgls.common.appcomm.api)
                implementation(projects.vgls.common.model.api)
                implementation(projects.vgls.android.bitmaps.real)
                implementation(projects.vgls.android.images.real)
                implementation(libs.sage.common.images.coil)
                implementation(projects.vgls.android.pdf.real)
                api(libs.sage.common.ui.composables)
                implementation(libs.sage.common.ui.perfCompose)
                implementation(projects.vgls.android.ui.theme.api)
                implementation(projects.vgls.common.strings.api)
                implementation(projects.vgls.common.trace.api)
                implementation(libs.jetbrains.compose.resources)
            }
        }
        // The PDF-renderer composables (PdfDisplayer/FakeBitmapDisplayer) drive pdf's androidMain
        // renderer; @Preview functions (extracted from the commonMain composables) also live here
        // (android tooling @Preview).
        named("androidMain") {
            dependencies {
                implementation(libs.androidx.activity.compose)
                implementation(libs.androidx.compose.ui.tooling.preview)
            }
        }
        // CrossfadeSheet's label test drives Coil's singleton loader through its own components, so the
        // test trees declare the same Coil artifacts the module itself uses. The plugin mirrors the
        // jvmTest specs onto androidDeviceTest, which declares them again rather than inheriting.
        named("jvmTest") {
            dependencies {
                implementation(kotlin("test"))
                implementation(libs.coil.kt.compose)
                implementation(libs.coil.kt.meta)
            }
        }
        named("androidDeviceTest") {
            dependencies {
                implementation(libs.coil.kt.compose)
                implementation(libs.coil.kt.meta)
            }
        }
    }
}

compose.resources {
    publicResClass = true
    generateResClass = ResourcesExtension.ResourceClassGeneration.Always
    packageOfResClass = "com.vgleadsheets.ui.components.generated.resources"
}
