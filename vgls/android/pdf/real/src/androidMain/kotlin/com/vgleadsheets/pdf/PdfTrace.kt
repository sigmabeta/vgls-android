package com.vgleadsheets.pdf

import android.os.Trace
import com.vgleadsheets.trace.TraceSections
import net.sigmabeta.sage.pdf.PdfRenderTrace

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

/** Wraps each SAGE page render in the [TraceSections.PDF_RENDER_PAGE] section the benchmark reads. */
object VglsPdfRenderTrace : PdfRenderTrace {
    override fun <T> around(block: () -> T): T = traceSection(TraceSections.PDF_RENDER_PAGE) { block() }
}

/**
 * Wraps each viewer region decode in the [TraceSections.PDF_RENDER_REGION] section the benchmark reads.
 * One call is one region, however many Pages the region touches.
 */
object VglsPdfRegionTrace : PdfRenderTrace {
    override fun <T> around(block: () -> T): T = traceSection(TraceSections.PDF_RENDER_REGION) { block() }
}
