package com.vgleadsheets.benchmark

import android.app.Activity
import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import java.util.concurrent.atomic.AtomicInteger

/**
 * Counts the app's activities that exist (created and not yet destroyed), so the reset can wait until the last
 * one is gone: a destroyed activity has cleared its `ViewModelStore`, which cancels every pending timer in it.
 *
 * Registered from a [ContentProvider] so it is in place before any activity of the process exists; that adds
 * one object creation to the benchmark build's startup and nothing to debug or release.
 */
object BenchmarkActivityTracker {
    private val alive = AtomicInteger(0)

    private val created = AtomicInteger(0)

    val liveActivities: Int get() = alive.get()

    /** Whether any activity has existed in this process; until one has, the app's image loader does not either. */
    val anyActivityCreated: Boolean get() = created.get() > 0

    fun install(application: Application) {
        application.registerActivityLifecycleCallbacks(
            object : Application.ActivityLifecycleCallbacks {
                override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
                    alive.incrementAndGet()
                    created.incrementAndGet()
                }

                // Runs after Activity.onDestroy, which is where ViewModels are cleared.
                override fun onActivityDestroyed(activity: Activity) {
                    alive.updateAndGet { count -> (count - 1).coerceAtLeast(0) }
                }

                override fun onActivityStarted(activity: Activity) = Unit
                override fun onActivityResumed(activity: Activity) = Unit
                override fun onActivityPaused(activity: Activity) = Unit
                override fun onActivityStopped(activity: Activity) = Unit
                override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            }
        )
    }
}

/** Installs [BenchmarkActivityTracker]; it serves no data. */
class BenchmarkTrackerInstaller : ContentProvider() {
    override fun onCreate(): Boolean {
        (context?.applicationContext as? Application)?.let(BenchmarkActivityTracker::install)
        return true
    }

    override fun query(
        uri: Uri,
        projection: Array<String>?,
        selection: String?,
        args: Array<String>?,
        order: String?
    ): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<String>?): Int = 0
}
