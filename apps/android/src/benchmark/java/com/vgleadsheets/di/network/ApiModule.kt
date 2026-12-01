package com.vgleadsheets.di.network

import com.vgleadsheets.fixture.network.FixtureVglsApi
import com.vgleadsheets.network.DisabledVgmMetadataApi
import com.vgleadsheets.network.SheetDownloadApi
import com.vgleadsheets.network.SheetDownloadApiImpl
import com.vgleadsheets.network.VglsApi
import com.vgleadsheets.network.VgmMetadataApi
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Named
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import io.ktor.client.HttpClient
import net.sigmabeta.sage.di.AppScope

/**
 * The benchmark build's APIs never touch the network: the update check is told nothing is newer, the
 * cover and photo mappings are "not modified". Sheets use the shipping download API; the HTTP client under it
 * answers from the bundled Fixture files (see [applyVariantNetworkPolicy]).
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
    fun provideSheetDownloadApi(
        @Named("VglsPdfUrl") baseUrl: String?,
        client: HttpClient,
    ): SheetDownloadApi = SheetDownloadApiImpl(
        client,
        requireNotNull(baseUrl) { "The benchmark build needs a sheet base URL: the fake API setting must be off." },
    )
}
