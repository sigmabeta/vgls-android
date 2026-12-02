package com.vgleadsheets.di

import com.vgleadsheets.fixture.FixtureConstants
import com.vgleadsheets.remaster.home.HomeModuleProvider
import com.vgleadsheets.remaster.home.HomeSectionOrder
import com.vgleadsheets.remaster.home.ProviderHomeSectionOrder
import com.vgleadsheets.remaster.home.RandomProvider
import com.vgleadsheets.remaster.home.SeededRandomProvider
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import net.sigmabeta.sage.di.AppScope
import net.sigmabeta.sage.time.JavaTimeProvider
import net.sigmabeta.sage.time.TimeProvider
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * The Fixture's clock and seed, so Home shows the same lists on every run and on any date. The clock is
 * noon UTC, which keeps the formatted date the same in every time zone within half a day of UTC.
 */
@BindingContainer
@ContributesTo(AppScope::class)
object ClockModule {
    private val fixedClock = object : Clock {
        override fun now(): Instant = Instant.fromEpochMilliseconds(FixtureConstants.CLOCK_MS)
    }

    @Provides
    @SingleIn(AppScope::class)
    fun provideTime(): TimeProvider = JavaTimeProvider(fixedClock)

    @Provides
    @SingleIn(AppScope::class)
    fun provideHomeRandomProvider(): RandomProvider = SeededRandomProvider(FixtureConstants.SEED)

    /** Equal-priority Home sections in module order, not in whichever order their modules finish loading. */
    @Provides
    @SingleIn(AppScope::class)
    fun provideHomeSectionOrder(provider: HomeModuleProvider): HomeSectionOrder =
        ProviderHomeSectionOrder.of(provider)
}
