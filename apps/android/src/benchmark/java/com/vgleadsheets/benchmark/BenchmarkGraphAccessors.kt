package com.vgleadsheets.benchmark

import androidx.sqlite.db.SupportSQLiteOpenHelper
import com.vgleadsheets.database.android.UserContentDatabase
import dev.zacsweers.metro.ContributesTo
import net.sigmabeta.sage.di.AppScope

/**
 * What the reset receiver needs from the app's live dependency graph. Metro merges every `@ContributesTo`
 * interface into the graph, so the instance behind `VglsApplication.appGraph` implements this in the benchmark
 * build only; the main source set names nothing here.
 */
@ContributesTo(AppScope::class)
interface BenchmarkGraphAccessors {
    val userContentDatabase: UserContentDatabase

    /** The factory the app opens its own databases with, so the pristine copy is opened by the same SQLite build. */
    val sqlOpenHelperFactory: SupportSQLiteOpenHelper.Factory
}
