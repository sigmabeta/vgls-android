package com.vgleadsheets.fixture.startup

import java.util.concurrent.atomic.AtomicBoolean

/**
 * Passes the first call on to [report] and swallows the rest.
 *
 * Every image-bearing row asks its host to report the app fully drawn as it composes, but Android
 * records only the first `reportFullyDrawn()`; a second one adds a log line and nothing else. The host
 * makes one reporter per Activity, so a recreated Activity (a warm launch) reports again.
 */
class OnceReporter(private val report: () -> Unit) : () -> Unit {
    private val reported = AtomicBoolean(false)

    override fun invoke() {
        if (reported.compareAndSet(false, true)) report()
    }
}
