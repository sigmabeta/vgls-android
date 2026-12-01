package com.vgleadsheets.di.network

import com.vgleadsheets.fixture.network.FixtureVglsApi
import com.vgleadsheets.fixture.network.NoNetworkSheetDownloadApi
import com.vgleadsheets.network.DisabledVgmMetadataApi
import com.vgleadsheets.network.SheetDownloadApi
import com.vgleadsheets.network.VglsApi
import com.vgleadsheets.network.VgmMetadataApi
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import net.sigmabeta.sage.di.AppScope

/**
 * The benchmark build's APIs never touch the network: the update check is told nothing is newer, the
 * cover and photo mappings are "not modified", and sheets must come from local files.
 */
@BindingContainer
@ContributesTo(AppScope::class)
object ApiModule {
    @Provides
    @SingleIn(AppScope::class)
    fun provideVglsApi(): VglsApi = FixtureVglsApi

    @Provides
    @SingleIn(AppScope::class)
    fun provideVgmMetadataApi(): VgmMetadataApi = DisabledVgmMetadataApi

    @Provides
    @SingleIn(AppScope::class)
    fun provideSheetDownloadApi(): SheetDownloadApi = NoNetworkSheetDownloadApi
}
