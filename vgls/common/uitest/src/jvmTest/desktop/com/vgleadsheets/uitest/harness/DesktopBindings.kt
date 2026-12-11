package com.vgleadsheets.uitest.harness

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import coil3.PlatformContext
import com.vgleadsheets.database.android.UserContentDatabase
import com.vgleadsheets.database.android.VglsDatabase
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Dispatchers
import net.sigmabeta.sage.di.AppScope

/**
 * The desktop's half of the test graph: the databases, in memory on the desktop app's SQLite driver,
 * and the platform context the fake image loader is built with.
 */
@BindingContainer
@ContributesTo(AppScope::class)
object DesktopBindings {
    @Provides
    @SingleIn(AppScope::class)
    fun provideVglsDatabase(): VglsDatabase = Room
        .inMemoryDatabaseBuilder<VglsDatabase>()
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()

    @Provides
    @SingleIn(AppScope::class)
    fun provideUserContentDatabase(): UserContentDatabase = Room
        .inMemoryDatabaseBuilder<UserContentDatabase>()
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()

    @Provides
    fun providePlatformContext(): PlatformContext = PlatformContext.INSTANCE
}
