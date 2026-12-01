package com.vgleadsheets.pdf

import android.os.Trace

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
