package com.vgleadsheets.di

import com.vgleadsheets.remaster.home.ArrivalHomeSectionOrder
import com.vgleadsheets.remaster.home.HomeSectionOrder
import com.vgleadsheets.remaster.home.RandomProvider
import com.vgleadsheets.remaster.home.SystemRandomProvider
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import net.sigmabeta.sage.di.AppScope
import net.sigmabeta.sage.time.JavaTimeProvider
import net.sigmabeta.sage.time.TimeProvider

/** The real clock and unseeded randomness. The benchmark build has a twin that fixes both. */
@BindingContainer
@ContributesTo(AppScope::class)
object ClockModule {
    @Provides
    @SingleIn(AppScope::class)
    fun provideTime(): TimeProvider = JavaTimeProvider()

    @Provides
    @SingleIn(AppScope::class)
    fun provideHomeRandomProvider(): RandomProvider = SystemRandomProvider()

    @Provides
    @SingleIn(AppScope::class)
    fun provideHomeSectionOrder(): HomeSectionOrder = ArrivalHomeSectionOrder
}
