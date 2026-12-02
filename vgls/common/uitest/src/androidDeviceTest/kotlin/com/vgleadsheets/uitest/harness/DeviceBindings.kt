package com.vgleadsheets.uitest.harness

import android.content.Context
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.vgleadsheets.database.android.UserContentDatabase
import com.vgleadsheets.database.android.VglsDatabase
import com.vgleadsheets.database.android.di.AndroidDatabaseModule
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import net.sigmabeta.sage.di.AppScope

/**
 * The device's half of the test graph. The Android [Context] is the instrumentation's target context,
 * which is the test APK itself; the fake image loader is built with it, as Coil's platform context.
 *
 * The databases are in memory, in place of the on-disk ones [AndroidDatabaseModule] (on the device
 * classpath through the shared DAO module) would open, so that each test starts from an empty
 * catalogue the way it does on the desktop.
 */
@BindingContainer
@ContributesTo(AppScope::class, replaces = [AndroidDatabaseModule::class])
object DeviceBindings {
    @Provides
    fun provideContext(): Context = InstrumentationRegistry.getInstrumentation().targetContext

    @Provides
    @SingleIn(AppScope::class)
    fun provideVglsDatabase(context: Context): VglsDatabase = Room
        .inMemoryDatabaseBuilder(context, VglsDatabase::class.java)
        .build()

    @Provides
    @SingleIn(AppScope::class)
    fun provideUserContentDatabase(context: Context): UserContentDatabase = Room
        .inMemoryDatabaseBuilder(context, UserContentDatabase::class.java)
        .build()
}
