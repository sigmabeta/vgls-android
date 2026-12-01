package com.vgleadsheets.di

import com.vgleadsheets.remaster.FirstContentReporterFactory
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import net.sigmabeta.sage.di.AppScope

/** Reports nothing: only the benchmark build, which has a twin of this, measures startup. */
@BindingContainer
@ContributesTo(AppScope::class)
object FirstContentModule {
    @Provides
    @SingleIn(AppScope::class)
    fun provideFirstContentReporterFactory(): FirstContentReporterFactory = FirstContentReporterFactory { null }
}
