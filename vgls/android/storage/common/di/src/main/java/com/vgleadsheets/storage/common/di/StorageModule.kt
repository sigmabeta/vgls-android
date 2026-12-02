package com.vgleadsheets.storage.common.di

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.di.AppScope
import net.sigmabeta.sage.logging.Hatchet
import net.sigmabeta.sage.storage.common.DataStoreStorage
import net.sigmabeta.sage.storage.common.Storage

@BindingContainer
@ContributesTo(AppScope::class)
object StorageModule {
    private val Context.dataStore by preferencesDataStore(name = "debug")

    // The DataStore is built inside this provider, not bound as a separate graph entry, because
    // Metro mishandles DataStore<Preferences> as a cross-module binding.
    @SingleIn(AppScope::class)
    @Provides
    fun provideStorage(
        context: Context,
        coroutineScope: CoroutineScope,
        dispatchers: SageDispatchers,
        hatchet: Hatchet
    ): Storage = DataStoreStorage(
        dataStore = context.dataStore,
        scope = coroutineScope,
        dispatchers = dispatchers,
        log = hatchet::v,
    )
}
