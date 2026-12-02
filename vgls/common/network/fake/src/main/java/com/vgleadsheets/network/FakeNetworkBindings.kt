package com.vgleadsheets.network

import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import net.sigmabeta.sage.di.AppScope
import net.sigmabeta.sage.ui.StringGenerator
import java.util.Random

/** The fake catalogue's names, drawn from the graph's seeded [Random], for every app graph. */
@BindingContainer
@ContributesTo(AppScope::class)
object FakeNetworkBindings {
    @Provides
    @SingleIn(AppScope::class)
    fun provideStringGenerator(random: Random): StringGenerator = StringGenerator(random)
}
