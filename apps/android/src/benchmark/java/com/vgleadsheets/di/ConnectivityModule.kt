package com.vgleadsheets.di

import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import net.sigmabeta.sage.connectivity.NetworkStatus
import net.sigmabeta.sage.connectivity.NetworkStatusProvider
import net.sigmabeta.sage.di.AppScope

/**
 * The benchmark build has no network (and no INTERNET permission), but its sheets and images are served
 * from local files by the HTTP client. The downloader and the fail-fast checks skip fetching unless the
 * status is ONLINE, so the status is pinned there; nothing is probed, since the answer can't change.
 */
@BindingContainer
@ContributesTo(AppScope::class)
object ConnectivityModule {
    @Provides
    @SingleIn(AppScope::class)
    fun provideNetworkStatusProvider(): NetworkStatusProvider = object : NetworkStatusProvider {
        override val status: StateFlow<NetworkStatus> = MutableStateFlow(NetworkStatus.ONLINE)

        override suspend fun checkApiAvailability() = Unit
    }
}
