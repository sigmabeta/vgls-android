package com.vgleadsheets.di

import com.vgleadsheets.fixture.startup.OnceReporter
import com.vgleadsheets.remaster.FirstContentReporterFactory
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import net.sigmabeta.sage.di.AppScope

/**
 * Reports each Activity fully drawn when its first image-bearing row composes, which the startup
 * macrobenchmark records as Time to first content. One reporter per Activity: a warm launch creates a
 * new Activity and reports again.
 */
@BindingContainer
@ContributesTo(AppScope::class)
object FirstContentModule {
    @Provides
    @SingleIn(AppScope::class)
    fun provideFirstContentReporterFactory(): FirstContentReporterFactory =
        FirstContentReporterFactory { activity -> OnceReporter { activity.reportFullyDrawn() } }
}
