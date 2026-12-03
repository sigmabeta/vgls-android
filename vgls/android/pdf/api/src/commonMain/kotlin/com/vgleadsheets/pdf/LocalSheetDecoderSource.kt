package com.vgleadsheets.pdf

import androidx.compose.runtime.staticCompositionLocalOf
import net.sigmabeta.sage.pdf.DocumentRegionDecoderSource

/**
 * Opens a whole Sheet for the viewer's page strip, downloading it first if it is not on disk. Its
 * config has no page number.
 *
 * Each app graph binds one: SAGE's PdfRenderer factory on Android, its PDFBox factory on desktop, and a
 * flat-colour fake in the UI-test graph. The app root provides it here.
 */
val LocalSheetDecoderSource = staticCompositionLocalOf<DocumentRegionDecoderSource> {
    error("No sheet decoder source provided; the app root provides one.")
}
