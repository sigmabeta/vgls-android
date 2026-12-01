package com.vgleadsheets.pdf

import android.os.Trace

/**
 * Names of the trace sections around PDF rendering. A macrobenchmark `TraceSectionMetric` matches on
 * these exact strings, so they are constants and must not be built at runtime.
 */
object PdfTraceSections {
    /** One whole page rendered to a bitmap (sheet thumbnails and list cards, via the Coil decoder). */
    const val RENDER_PAGE = "VGLS.PdfRenderPage"

    /** One viewer region (a zoomable tile) rendered to a bitmap. */
    const val RENDER_REGION = "VGLS.PdfRenderRegion"
}

/**
 * Runs [block] inside a [Trace] section called [name]. [block] must not suspend: a section has to
 * begin and end on one thread, and the `finally` keeps it balanced when rendering throws.
 */
internal inline fun <T> traceSection(name: String, block: () -> T): T {
    Trace.beginSection(name)
    try {
        return block()
    } finally {
        Trace.endSection()
    }
}
