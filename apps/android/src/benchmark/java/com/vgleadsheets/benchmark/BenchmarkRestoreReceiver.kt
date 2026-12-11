package com.vgleadsheets.benchmark

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.vgleadsheets.fixture.restore.FixtureDatabase
import com.vgleadsheets.fixture.restore.FixtureManifestInfo
import com.vgleadsheets.fixture.restore.FixtureRestorer
import io.requery.android.database.sqlite.SQLiteDatabase
import java.io.File

/**
 * Puts the bundled Fixture databases where the app opens them, on request from a shell:
 *
 *     adb shell am broadcast -n com.vgleadsheets.benchmark/com.vgleadsheets.benchmark.BenchmarkRestoreReceiver
 *
 * It is an ordered broadcast, so `am` waits for it and prints the outcome: `result=-1` and
 * `data="FIXTURE_READY ..."` when the databases are in place and open, `result=0` and
 * `data="FIXTURE_FAILED ..."` otherwise. Protected by DUMP, which the shell holds and apps normally don't.
 *
 * Replacing a database under a process that has it open is not safe, so the caller must force-stop the
 * app after a successful restore and before launching it. The receiver itself never touches the app's
 * dependency graph, so a cold process restored this way has nothing open.
 */
class BenchmarkRestoreReceiver : BroadcastReceiver() {
    @Suppress("TooGenericExceptionCaught")
    override fun onReceive(context: Context, intent: Intent) {
        val outcome = try {
            Outcome(Activity.RESULT_OK, ready(restore(context)))
        } catch (ex: Exception) {
            Log.e(TAG, "Fixture restore failed", ex)
            Outcome(Activity.RESULT_CANCELED, "FIXTURE_FAILED ${ex.javaClass.simpleName}: ${ex.message}")
        }

        Log.i(TAG, outcome.data)
        if (isOrderedBroadcast) {
            setResult(outcome.code, outcome.data, null)
        }
    }

    private fun restore(context: Context): Verified {
        val databaseDirectory = context.getDatabasePath(FixtureDatabase.CATALOG.fileName).parentFile
            ?: error("No database directory.")

        val manifest = FixtureRestorer(
            readAsset = { name -> context.assets.open("$ASSET_DIRECTORY/$name") },
            databaseDirectory = databaseDirectory,
        ).restore()

        // Opens each file with the same SQLite build the release app uses (Requery), which is what
        // matters for files written by a JVM's bundled SQLite.
        return Verified(
            manifest = manifest,
            catalog = inspect(File(databaseDirectory, FixtureDatabase.CATALOG.fileName), manifest.catalogSchemaVersion),
            userContent = inspect(
                File(databaseDirectory, FixtureDatabase.USER_CONTENT.fileName),
                manifest.userContentSchemaVersion,
            ),
        )
    }

    private fun inspect(file: File, expectedVersion: Int): Inspection {
        val database = SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY)
        return database.use {
            val version = it.version
            val integrity = it.rawQuery("PRAGMA integrity_check", null).use { cursor ->
                cursor.moveToFirst()
                cursor.getString(0)
            }
            val identity = it.rawQuery(IDENTITY_QUERY, null).use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else "missing"
            }
            check(version == expectedVersion) { "${file.name} is at version $version, expected $expectedVersion." }
            check(integrity == "ok") { "${file.name} failed its integrity check: $integrity." }
            Inspection(version, identity)
        }
    }

    private fun ready(verified: Verified): String = with(verified) {
        "FIXTURE_READY hash=${manifest.fixtureHash} clockMs=${manifest.clockMs} " +
            "catalogVersion=${catalog.version} catalogIdentity=${catalog.identity} " +
            "userContentVersion=${userContent.version} userContentIdentity=${userContent.identity}"
    }

    private class Outcome(val code: Int, val data: String)

    private class Inspection(val version: Int, val identity: String)

    private class Verified(val manifest: FixtureManifestInfo, val catalog: Inspection, val userContent: Inspection)

    companion object {
        /** Where the build puts the Fixture's database files and manifest inside the APK's assets. */
        const val ASSET_DIRECTORY = "fixture/databases"

        const val TAG = "VglsBenchmark"

        private const val IDENTITY_QUERY = "SELECT identity_hash FROM room_master_table WHERE id = 42"
    }
}
