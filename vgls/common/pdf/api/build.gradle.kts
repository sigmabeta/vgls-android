plugins {
    alias(libs.plugins.sage.kmp)
    // LocalSheetDecoderSource is a CompositionLocal.
    alias(libs.plugins.sage.compose.kmp)
}

kotlin {
    android {
        namespace = "com.vgleadsheets.pdf.api"
    }

    sourceSets {
        // The viewer's seam for opening a Sheet: SAGE's DocumentRegionDecoderSource, provided at the app
        // root. The bindings live in each app graph.
        named("commonMain") {
            dependencies {
                api(libs.sage.common.pdf)
            }
        }
    }
}
