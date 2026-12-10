package com.vgleadsheets.trace

/**
 * The names of VGLS's own trace sections. A macrobenchmark `TraceSectionMetric` matches on these exact
 * strings, so the app code that opens a section and the benchmark that sums it share one definition, and
 * they are constants that must not be built at runtime. (Image sections belong to SAGE's composables.)
 */
object TraceSections {
    /** One whole page rendered to a bitmap (sheet thumbnails and list cards, via the Coil decoder). */
    const val PDF_RENDER_PAGE = "VGLS.PdfRenderPage"

    /** One viewer region decode, covering every Page the region touches. */
    const val PDF_RENDER_REGION = "VGLS.PdfRenderRegion"

    /** [com.vgleadsheets.composables.subs.PdfThumbnail]'s composition. */
    const val PDF_THUMBNAIL = "VGLS.PdfThumbnail"

    /** The crossfading sheet image's composition. */
    const val CROSSFADE_SHEET = "VGLS.CrossfadeSheet"
}
