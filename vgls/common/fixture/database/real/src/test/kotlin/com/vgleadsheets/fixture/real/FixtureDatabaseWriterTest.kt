package com.vgleadsheets.fixture.real

import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.vgleadsheets.database.android.UserContentDatabase
import com.vgleadsheets.database.android.VglsDatabase
import com.vgleadsheets.fixture.FixtureConstants
import com.vgleadsheets.fixture.FixtureConstants.CLOCK_MS
import com.vgleadsheets.fixture.FixtureConstants.MS_PER_DAY
import com.vgleadsheets.fixture.FixtureGenerator
import com.vgleadsheets.fixture.hash
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File
import java.nio.file.Files

class FixtureDatabaseWriterTest {
    @Test
    fun outputIsOnlyTheTwoDatabasesAndTheManifest() {
        assertEquals(
            setOf("vgls-database", "user-content-database", "fixture-manifest.json"),
            outputDir.list()!!.toSet(),
        )
    }

    @Test
    fun catalogHasTheExpectedCountsAndRelations() = withCatalog { db ->
        val games = db.gameDao().getAll().first()
        val songs = db.songDao().getAll().first()
        val composers = db.composerDao().getAll().first()
        assertEquals(626, games.size)
        assertEquals(487, composers.size)
        assertEquals(1674, songs.size)

        assertTrue(songs.all { it.pageCount in 1..6 && it.altPageCount in 0..6 && it.lyricPageCount in 0..6 })
        assertTrue("average ${songs.map { it.pageCount }.average()}", songs.map { it.pageCount }.average() in 1.3..1.5)

        // Game detail: the biggest game lists many songs; composer detail likewise.
        val bigGame = games.maxBy { it.songCount }
        assertEquals(bigGame.songCount, db.songDao().getForGameSync(bigGame.id).size)
        assertTrue(bigGame.songCount >= 20)
        val bigComposer = composers.maxBy { it.songCount }
        assertEquals(bigComposer.songCount, db.songDao().getForComposerSync(bigComposer.id).size)
        assertTrue(bigComposer.songCount >= 20)

        assertTrue(songs.all { db.composerDao().getForSongSync(it.id).isNotEmpty() })
        assertTrue(songs.take(50).all { db.tagValueDao().getForSongSync(it.id).isNotEmpty() })
        assertTrue(db.gameAliasDao().getAll().first().isNotEmpty())
        assertTrue(db.composerAliasDao().getAll().first().isNotEmpty())
        assertTrue(db.songAliasDao().getAll().first().isNotEmpty())
        assertEquals(4, db.tagKeyDao().getAll().first().size)
        assertEquals(CLOCK_MS, db.dbStatisticsDao().getTime(2).first()!!.time_ms)
    }

    @Test
    fun historyWindowsAreRelativeToTheFixedClock() = withUserContent { db ->
        val songCounts = db.songPlayCountDao().getMostPlays().first()
        val allHistory = catalog.plays
        val recent = allHistory.groupBy { it.songId }.filterValues { it.size == 1 }
        assertTrue(recent.isNotEmpty())

        // The most-played songs all have repeated plays and a latest play older than the minimum age.
        assertEquals(10, songCounts.size)
        assertTrue(songCounts.all { it.playCount > 1 })
        val minimumAgeMs = FixtureConstants.MOST_PLAYED_MINIMUM_AGE_DAYS * MS_PER_DAY
        assertTrue(songCounts.all { CLOCK_MS - it.mostRecentPlay > minimumAgeMs })

        val history = db.songHistoryEntryDao().getMostPlays().first()
        assertEquals(10, history.size)
        assertTrue(history.all { CLOCK_MS - it.timeMs in 0 until FixtureConstants.RECENT_WINDOW_DAYS * MS_PER_DAY })

        assertTrue(db.gamePlayCountDao().getMostPlays().first().all { it.playCount > 1 })
        assertTrue(db.composerPlayCountDao().getMostPlays().first().all { it.playCount > 1 })
        assertTrue(db.tagValuePlayCountDao().getMostPlays().first().count { it.playCount > 4 } >= 5)
    }

    @Test
    fun userContentCarriesFavoritesAndSearches() = withUserContent { db ->
        assertEquals(catalog.favoriteSongIds, db.favoriteSongDao().getAll().first().map { it.id }.sorted())
        assertEquals(catalog.favoriteGameIds, db.favoriteGameDao().getAll().first().map { it.id }.sorted())
        assertEquals(catalog.favoriteComposerIds, db.favoriteComposerDao().getAll().first().map { it.id }.sorted())
        assertEquals(catalog.searches.size, db.searchHistoryDao().getRecentEntries().first().size)
    }

    @Test
    fun databasesAreSingleFilesWithRoomsIdentityAndVersion() {
        listOf(
            "vgls-database" to FixtureDatabaseWriter.CATALOG_SCHEMA_VERSION,
            "user-content-database" to FixtureDatabaseWriter.USER_CONTENT_SCHEMA_VERSION
        ).forEach { (name, version) ->
            val file = File(outputDir, name)
            val connection = BundledSQLiteDriver().open(file.absolutePath)
            try {
                connection.prepare("PRAGMA user_version").use {
                    assertTrue(it.step())
                    assertEquals(version.toLong(), it.getLong(0))
                }
                connection.prepare("PRAGMA journal_mode").use {
                    assertTrue(it.step())
                    assertNotEquals("wal", it.getText(0).lowercase())
                }
                connection.prepare("SELECT identity_hash FROM room_master_table").use {
                    assertTrue(it.step())
                    assertTrue(it.getText(0).isNotBlank())
                }
            } finally {
                connection.close()
            }
        }
    }

    @Test
    fun manifestHoldsTheHashSeedAndClock() {
        val text = File(outputDir, "fixture-manifest.json").readText()
        assertTrue(text.contains("\"fixtureHash\": \"${catalog.hash}\""))
        assertTrue(text.contains("\"seed\": ${FixtureConstants.SEED}"))
        assertTrue(text.contains("\"clockMs\": $CLOCK_MS"))
    }

    @Test
    fun theHashDoesNotDependOnTheDatabaseBytes() {
        val other = Files.createTempDirectory("fixture-again").toFile()
        try {
            FixtureDatabaseWriter.write(FixtureGenerator.generate(), other)
            assertEquals(
                File(outputDir, "fixture-manifest.json").readText(),
                File(other, "fixture-manifest.json").readText(),
            )
        } finally {
            other.deleteRecursively()
        }
    }

    @Test
    fun aDifferentSeedChangesTheHashAndTheManifest() {
        val other = FixtureGenerator.generate(seed = 7)
        assertNotEquals(catalog.hash, other.hash)
        assertNotEquals(FixtureManifest.render(catalog), FixtureManifest.render(other))
    }

    private fun withCatalog(block: suspend (VglsDatabase) -> Unit) {
        val db = open<VglsDatabase>("vgls-database")
        try {
            runBlocking { block(db) }
        } finally {
            db.close()
        }
    }

    private fun withUserContent(block: suspend (UserContentDatabase) -> Unit) {
        val db = open<UserContentDatabase>("user-content-database")
        try {
            runBlocking { block(db) }
        } finally {
            db.close()
        }
    }

    // Opens a copy, as the app would: Room validates the identity hash and version, with no migrations
    // or destructive fallback configured, so a mismatch fails here.
    private inline fun <reified T : RoomDatabase> open(name: String): T {
        val copy = File(Files.createTempDirectory("fixture-open").toFile(), name)
        File(outputDir, name).copyTo(copy)
        return Room.databaseBuilder<T>(name = copy.absolutePath)
            .setDriver(BundledSQLiteDriver())
            .build()
    }

    companion object {
        private val catalog = FixtureGenerator.generate()
        private lateinit var outputDir: File

        @BeforeClass
        @JvmStatic
        fun generate() {
            outputDir = Files.createTempDirectory("fixture-databases").toFile()
            FixtureDatabaseWriter.write(catalog, outputDir)
        }
    }
}
