package com.vgleadsheets.benchmark

import android.app.Activity
import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.room.Room
import androidx.room.RoomDatabase
import coil3.SingletonImageLoader
import com.vgleadsheets.database.android.UserContentDatabase
import com.vgleadsheets.VglsApplication
import com.vgleadsheets.fixture.restore.FixtureDatabase
import com.vgleadsheets.fixture.restore.FixtureManifestInfo
import com.vgleadsheets.fixture.reset.UserContentResetter
import kotlinx.coroutines.runBlocking
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/**
 * Puts a running benchmark app back to the Fixture's state between measured iterations, without restarting it:
 *
 *     adb shell am broadcast -n com.vgleadsheets.benchmark/com.vgleadsheets.benchmark.BenchmarkResetReceiver
 *
 * An ordered broadcast, so `am` waits and prints `result=-1, data="RESET_READY ..."` once everything below is
 * done, or `result=0, data="RESET_FAILED ..."`. Protected by DUMP like the restore receiver. In order:
 *
 * 1. Finish every task of the app and wait until its activities are destroyed. That clears the viewer's
 *    ViewModel, whose `viewModelScope` (and so the ten-second play timer) is cancelled with it.
 * 2. Clear Coil's memory cache (the singleton the composables use). Image and sheet files stay on disk.
 * 3. Rewrite user content from the bundled Fixture copy through the open Room database ([UserContentResetter]),
 *    which also undoes a play that was written after all. `changedTables` names what differed before the rewrite.
 *
 * The process is kept, so classes, JIT output and the open databases stay as warm as in a real session.
 */
class BenchmarkResetReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val appContext = context.applicationContext
        thread(name = "benchmark-reset") {
            val outcome = runCatching { reset(appContext) }.fold(
                onSuccess = { Activity.RESULT_OK to it },
                onFailure = {
                    Log.e(BenchmarkRestoreReceiver.TAG, "Benchmark reset failed", it)
                    Activity.RESULT_CANCELED to "RESET_FAILED ${it.javaClass.simpleName}: ${it.message}"
                },
            )
            Log.i(BenchmarkRestoreReceiver.TAG, outcome.second)
            pending.setResult(outcome.first, outcome.second, null)
            pending.finish()
        }
    }

    private fun reset(context: Context): String {
        check(finishActivities(context)) { "An activity was still alive after $WAIT_FOR_ACTIVITIES_MS ms." }

        val graph = (context as VglsApplication).appGraph as BenchmarkGraphAccessors
        val cleared = clearImageMemoryCache(context)

        val manifest = context.assets.open("${BenchmarkRestoreReceiver.ASSET_DIRECTORY}/fixture-manifest.json")
            .use { FixtureManifestInfo.parse(it.readBytes().decodeToString()) }
        val result = withPristineDatabase(context, graph) { pristine ->
            runBlocking { UserContentResetter(graph.userContentDatabase).reset(pristine) }
        }

        val changedTables = result.changedTables.joinToString(",").ifEmpty { "none" }
        return "RESET_READY hash=${manifest.fixtureHash} activitiesGone=true imageMemoryCleared=$cleared " +
            "userContentPasses=${result.passes} changedTables=$changedTables"
    }

    /**
     * Opens a copy of the bundled user-content database as a database of its own (in the cache directory, with a
     * rollback journal so nothing but one file is ever written), and removes every trace of it afterwards.
     */
    private fun <T> withPristineDatabase(
        context: Context,
        graph: BenchmarkGraphAccessors,
        block: (UserContentDatabase) -> T,
    ): T {
        val directory = File(context.cacheDir, PRISTINE_DIRECTORY).apply { mkdirs() }
        val files = SIDECARS.map { File(directory, FixtureDatabase.USER_CONTENT.fileName + it) }
        files.forEach { it.delete() }
        context.assets.open("${BenchmarkRestoreReceiver.ASSET_DIRECTORY}/${FixtureDatabase.USER_CONTENT.fileName}")
            .use { input -> files.first().outputStream().use { input.copyTo(it) } }

        val pristine = Room
            .databaseBuilder(context, UserContentDatabase::class.java, files.first().absolutePath)
            .openHelperFactory(graph.sqlOpenHelperFactory)
            .setJournalMode(RoomDatabase.JournalMode.TRUNCATE)
            .build()
        return try {
            block(pristine)
        } finally {
            pristine.close()
            files.forEach { it.delete() }
        }
    }

    /** Returns whether the last activity was destroyed within the wait. */
    private fun finishActivities(context: Context): Boolean {
        val activityManager = context.getSystemService(ActivityManager::class.java)
        val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(WAIT_FOR_ACTIVITIES_MS)
        while (true) {
            // Repeated, because a task can come back (a relaunch in flight) while the first one is dying.
            activityManager.appTasks.forEach { it.finishAndRemoveTask() }
            if (BenchmarkActivityTracker.liveActivities == 0 && activityManager.appTasks.isEmpty()) {
                break
            }
            if (System.nanoTime() > deadline) {
                return false
            }
            Thread.sleep(POLL_MS)
        }
        // Whatever the main thread queued while the last activity went away has run once this returns.
        val drained = CountDownLatch(1)
        Handler(Looper.getMainLooper()).post { drained.countDown() }
        return drained.await(WAIT_FOR_ACTIVITIES_MS, TimeUnit.MILLISECONDS)
    }

    /**
     * Clears the loader the composables use: Coil's singleton, which the app installs when the first activity reads
     * its dependencies. Nothing is read from the graph for this (it builds a new loader per read, and a second
     * loader means a second disk cache on the same directory). Before any activity existed there is no app loader
     * to clear, and asking Coil for the singleton would install a default one in its place.
     */
    private fun clearImageMemoryCache(context: Context): String {
        // Asking Coil for the singleton before an activity exists would install a default loader.
        val cache = if (BenchmarkActivityTracker.anyActivityCreated) {
            SingletonImageLoader.get(context).memoryCache
        } else {
            null
        }
        val size = cache?.size
        cache?.clear()
        return if (size == null) "none" else "${size}B"
    }

    private companion object {
        const val PRISTINE_DIRECTORY = "benchmark-pristine"
        val SIDECARS = listOf("", "-journal", "-wal", "-shm")
        const val WAIT_FOR_ACTIVITIES_MS = 5_000L
        const val POLL_MS = 25L
    }
}
