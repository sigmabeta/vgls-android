package com.vgleadsheets.fixture.restore

import com.vgleadsheets.fixture.FixtureConstants
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** The Fixture's two databases; a restore can target either or both. */
enum class FixtureDatabase(val fileName: String) {
    CATALOG(FixtureConstants.CATALOG_DATABASE_NAME),
    USER_CONTENT(FixtureConstants.USER_CONTENT_DATABASE_NAME),
}

/** What the manifest stored beside the databases says, for a harness to log and compare. */
data class FixtureManifestInfo(
    val fixtureHash: String,
    val clockMs: Long,
    val catalogSchemaVersion: Int,
    val userContentSchemaVersion: Int,
) {
    companion object {
        /** Reads the small JSON the generator writes; the format is ours, so a field scan is enough. */
        fun parse(text: String): FixtureManifestInfo = FixtureManifestInfo(
            fixtureHash = field(text, "fixtureHash", "\"([0-9a-f]+)\""),
            clockMs = field(text, "clockMs", "(-?\\d+)").toLong(),
            catalogSchemaVersion = field(text, "catalogSchemaVersion", "(\\d+)").toInt(),
            userContentSchemaVersion = field(text, "userContentSchemaVersion", "(\\d+)").toInt(),
        )

        private fun field(text: String, name: String, valuePattern: String): String =
            Regex("\"$name\"\\s*:\\s*$valuePattern").find(text)?.groupValues?.get(1)
                ?: throw FixtureRestoreException("Fixture manifest has no $name.")
    }
}

class FixtureRestoreException(message: String, cause: Throwable? = null) : IOException(message, cause)

/**
 * Puts the Fixture's database files where the app opens them, from bytes the build bundled.
 *
 * Each file is written beside its destination and renamed over it, so a failure leaves the previous
 * file whole. Stale journal files from a previous database are removed first: a leftover write-ahead
 * log would be replayed onto the new file. This does not and cannot make a database that a live
 * process holds open safe to replace; the caller restarts the process afterwards.
 *
 * @param readAsset opens a bundled file by its name (`vgls-database`, `fixture-manifest.json`, ...).
 */
class FixtureRestorer(
    private val readAsset: (name: String) -> InputStream,
    private val databaseDirectory: File,
) {
    fun restore(targets: Set<FixtureDatabase> = FixtureDatabase.entries.toSet()): FixtureManifestInfo {
        val manifestText = readAsset(FixtureConstants.MANIFEST_NAME).use { it.readBytes().decodeToString() }
        val manifest = FixtureManifestInfo.parse(manifestText)

        if (!databaseDirectory.isDirectory && !databaseDirectory.mkdirs()) {
            throw FixtureRestoreException("Cannot create ${databaseDirectory.path}.")
        }

        // Stage everything before replacing anything, so a missing asset can't leave half a Fixture.
        val staged = mutableListOf<Pair<FixtureDatabase, File>>()
        try {
            targets.forEach { database -> staged += database to stage(database) }
        } catch (ex: FixtureRestoreException) {
            staged.forEach { (_, tempFile) -> tempFile.delete() }
            throw ex
        }
        staged.forEach { (database, tempFile) -> replace(database, tempFile) }

        return manifest
    }

    private fun stage(database: FixtureDatabase): File {
        val tempFile = File(databaseDirectory, database.fileName + TEMP_SUFFIX)
        try {
            readAsset(database.fileName).use { input ->
                tempFile.outputStream().use { output ->
                    input.copyTo(output)
                    output.flush()
                    output.fd.sync()
                }
            }
        } catch (ex: IOException) {
            tempFile.delete()
            throw FixtureRestoreException("Cannot stage ${database.fileName}: ${ex.message}", ex)
        }
        return tempFile
    }

    private fun replace(database: FixtureDatabase, tempFile: File) {
        SIDECAR_SUFFIXES.forEach { suffix -> File(databaseDirectory, database.fileName + suffix).delete() }
        Files.move(
            tempFile.toPath(),
            File(databaseDirectory, database.fileName).toPath(),
            StandardCopyOption.REPLACE_EXISTING,
            StandardCopyOption.ATOMIC_MOVE,
        )
    }

    private companion object {
        const val TEMP_SUFFIX = ".fixture-restore"
        val SIDECAR_SUFFIXES = listOf("-wal", "-shm", "-journal")
    }
}
