package com.vgleadsheets.fixture.reset

import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.useReaderConnection
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.SQLiteStatement
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.vgleadsheets.database.android.UserContentDatabase
import com.vgleadsheets.database.android.enitity.FavoriteSongEntity
import com.vgleadsheets.database.android.enitity.SearchHistoryEntryEntity
import com.vgleadsheets.database.android.enitity.SongHistoryEntryEntity
import com.vgleadsheets.fixture.FixtureCatalog
import com.vgleadsheets.fixture.FixtureConstants
import com.vgleadsheets.fixture.FixtureGenerator
import com.vgleadsheets.fixture.real.FixtureDatabaseWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import java.util.Collections
import java.util.concurrent.atomic.AtomicInteger

class UserContentResetterTest {
    @Test
    fun resetUndoesAPlayAndEverythingElseUserContentHolds() = withLive { live, pristine ->
        recordAPlay(live)
        live.favoriteSongDao().insert(FavoriteSongEntity(id = 999_999))
        live.searchHistoryDao().insert(SearchHistoryEntryEntity(query = "never searched", timeMs = 5))
        assertNotEquals(snapshot(pristine), snapshot(live))

        val result = UserContentResetter(live).reset(pristine)

        assertEquals(snapshot(pristine), snapshot(live))
        assertEquals(catalog.plays.size, allHistory(live).size)
        assertEquals(1, result.passes)
        assertEquals(
            listOf("favorite_song", "search_history_entry", "song_history_entry", "song_play_count"),
            result.changedTables,
        )
    }

    @Test
    fun anUntouchedDatabaseReportsNoChangedTables() = withLive { live, pristine ->
        assertEquals(emptyList<String>(), UserContentResetter(live).reset(pristine).changedTables)
    }

    @Test
    fun resetIsIdempotent() = withLive { live, pristine ->
        recordAPlay(live)
        val resetter = UserContentResetter(live)
        resetter.reset(pristine)
        val once = snapshot(live)

        val second = resetter.reset(pristine)

        assertEquals(once, snapshot(live))
        assertEquals(emptyList<String>(), second.changedTables)
    }

    @Test
    fun theNextPlayAfterAResetGetsTheSameIdAsItDidTheFirstTime() = withLive { live, pristine ->
        val first = recordAPlay(live)
        UserContentResetter(live).reset(pristine)
        assertEquals(first, recordAPlay(live))
    }

    @Test
    fun observersOfTheOpenDatabaseSeeTheReset() = withLive { live, pristine ->
        recordAPlay(live)
        val withPlay = live.songHistoryEntryDao().getMostPlays().first()

        val seen = coroutineScope {
            val collected = async(Dispatchers.IO) {
                withTimeout(OBSERVE_TIMEOUT_MS) { live.songHistoryEntryDao().getMostPlays().take(2).toList() }
            }
            delay(SETTLE_MS)
            UserContentResetter(live).reset(pristine)
            collected.await()
        }

        assertEquals(withPlay, seen.first())
        assertEquals(pristine.songHistoryEntryDao().getMostPlays().first(), seen.last())
    }

    @Test
    fun theCatalogDatabaseAndThePristineCopyAreNotTouched() = withLive { live, pristine ->
        val catalogFile = File(dirOf(live), FixtureConstants.CATALOG_DATABASE_NAME)
        val before = sha256(catalogFile)
        val pristineBefore = sha256(pristineFile)
        recordAPlay(live)

        UserContentResetter(live).reset(pristine)

        assertEquals(before, sha256(catalogFile))
        assertEquals(pristineBefore, sha256(pristineFile))
        assertFalse(File("${pristineFile.path}-journal").exists() && File("${pristineFile.path}-journal").length() > 0)
    }

    @Test
    fun aWalDatabaseWithSeveralReadersIsResetAndEveryReaderSeesIt() = withLive(wal = true) { live, pristine ->
        recordAPlay(live)
        val resetter = UserContentResetter(live)

        val result = coroutineScope {
            // Readers keep running on other pooled connections while the reset takes the write lock.
            val readers = (1..READERS).map {
                async(Dispatchers.IO) { repeat(READS) { live.songHistoryEntryDao().getMostPlays().first() } }
            }
            val outcome = resetter.reset(pristine)
            readers.forEach { it.await() }
            outcome
        }

        assertEquals(listOf("song_history_entry", "song_play_count"), result.changedTables)
        repeat(READS) { assertEquals(snapshot(pristine), snapshot(live)) }
    }

    @Test
    fun everyStatementOnTheLiveDatabaseRunsInsideATransactionOnOneConnection() {
        val log = StatementLog()
        withLive(wal = true, driver = RecordingDriver(BundledSQLiteDriver(), log)) { live, pristine ->
            recordAPlay(live)
            log.clear()

            UserContentResetter(live).reset(pristine)

            val ours = log.entries().filter { it.sql.startsWith(UserContentResetter.MARKER) }
            assertTrue("no statements were recorded", ours.size > 10)
            val connections = ours.map { it.connection }.toSet()
            assertEquals("connections used: $connections", 1, connections.size)
            assertTrue(
                "statements outside a transaction: ${log.outsideTransaction().map { it.sql }}",
                log.outsideTransaction().isEmpty(),
            )
        }
    }

    @Test
    fun theAffinityCheckCatchesAReadOnAnotherConnectionOutsideATransaction() {
        val log = StatementLog()
        withLive(wal = true, driver = RecordingDriver(BundledSQLiteDriver(), log)) { live, _ ->
            log.clear()
            live.useReaderConnection { it.usePrepared("${UserContentResetter.MARKER}SELECT 1") { s -> s.step() } }

            assertEquals(1, log.outsideTransaction().size)
        }
    }

    private fun recordAPlay(live: UserContentDatabase): Long = runBlocking {
        val song = catalog.songs.first()
        live.songHistoryEntryDao().insert(SongHistoryEntryEntity(songId = song.id, timeMs = LATE_PLAY_MS))
        live.songPlayCountDao().incrementPlayCount(song.id, LATE_PLAY_MS)
        allHistory(live).maxOf { it[0] }
    }

    /** Every history row, not just the ten the DAO's query returns. */
    private fun allHistory(db: UserContentDatabase): List<List<Long>> = runBlocking {
        db.useReaderConnection { connection ->
            connection.usePrepared("SELECT id, songId, timeMs FROM ${SongHistoryEntryEntity.TABLE} ORDER BY id") { st ->
                buildList { while (st.step()) add(listOf(st.getLong(0), st.getLong(1), st.getLong(2))) }
            }
        }
    }

    private class Snapshot(
        val history: List<List<Long>>,
        val songCounts: List<Any>,
        val favorites: List<Long>,
        val searches: List<Any>,
    ) {
        override fun equals(other: Any?) = other is Snapshot &&
            history == other.history && songCounts == other.songCounts &&
            favorites == other.favorites && searches == other.searches

        override fun hashCode() = history.hashCode()
    }

    private fun snapshot(db: UserContentDatabase): Snapshot = runBlocking {
        Snapshot(
            history = allHistory(db),
            songCounts = db.songPlayCountDao().getMostPlays().first(),
            favorites = db.favoriteSongDao().getAll().first().map { it.id }.sorted(),
            searches = db.searchHistoryDao().getRecentEntries().first(),
        )
    }

    private val liveDirs = Collections.synchronizedMap(mutableMapOf<UserContentDatabase, File>())

    private fun dirOf(live: UserContentDatabase): File = liveDirs.getValue(live)

    private fun withLive(
        wal: Boolean = false,
        driver: SQLiteDriver = BundledSQLiteDriver(),
        block: suspend (UserContentDatabase, UserContentDatabase) -> Unit,
    ) {
        val dir = Files.createTempDirectory("reset-test").toFile()
        outputDir.listFiles()!!.forEach { it.copyTo(File(dir, it.name)) }
        val liveFile = File(dir, FixtureConstants.USER_CONTENT_DATABASE_NAME)
        // The same bytes the app copies out of its assets, opened as a second database of their own.
        liveFile.copyTo(pristineFile, overwrite = true)
        val live = open(liveFile, driver, wal)
        val pristine = open(pristineFile, BundledSQLiteDriver(), wal = false)
        liveDirs[live] = dir
        try {
            runBlocking { block(live, pristine) }
        } finally {
            live.close()
            pristine.close()
        }
    }

    private fun open(file: File, driver: SQLiteDriver, wal: Boolean): UserContentDatabase =
        Room.databaseBuilder<UserContentDatabase>(file.absolutePath)
            .setDriver(driver)
            .setJournalMode(
                if (wal) RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING else RoomDatabase.JournalMode.TRUNCATE
            )
            .build()

    private fun sha256(file: File) = MessageDigest.getInstance("SHA-256").digest(file.readBytes()).toList()

    private class Statement(val connection: Int, val sql: String, val inTransaction: Boolean)

    /** What each pooled connection was asked to run, and whether it had a transaction open at the time. */
    private class StatementLog {
        private val events = Collections.synchronizedList(mutableListOf<Statement>())
        private val depth = Collections.synchronizedMap(mutableMapOf<Int, Int>())

        fun clear() = events.clear()

        fun entries(): List<Statement> = synchronized(events) { events.toList() }

        fun outsideTransaction() = entries().filter {
            it.sql.startsWith(UserContentResetter.MARKER) && !it.inTransaction
        }

        fun record(connection: Int, sql: String) {
            val upper = sql.trimStart().uppercase()
            val open = depth.getOrDefault(connection, 0) > 0
            when {
                upper.startsWith("BEGIN") -> depth[connection] = 1
                listOf("COMMIT", "END", "ROLLBACK").any(upper::startsWith) -> depth[connection] = 0
            }
            events += Statement(connection, sql, open)
        }
    }

    private class RecordingDriver(private val delegate: SQLiteDriver, private val log: StatementLog) : SQLiteDriver {
        private val ids = AtomicInteger()

        override fun open(fileName: String): SQLiteConnection =
            Recording(delegate.open(fileName), ids.incrementAndGet(), log)

        override val hasConnectionPool: Boolean get() = delegate.hasConnectionPool
    }

    private class Recording(
        private val delegate: SQLiteConnection,
        private val id: Int,
        private val log: StatementLog,
    ) : SQLiteConnection by delegate {
        // Logged when a statement runs, not when it is prepared: Room caches prepared statements per connection.
        override fun prepare(sql: String): SQLiteStatement = Stepping(delegate.prepare(sql), id, sql, log)
    }

    private class Stepping(
        private val delegate: SQLiteStatement,
        private val connection: Int,
        private val sql: String,
        private val log: StatementLog,
    ) : SQLiteStatement by delegate {
        override fun step(): Boolean {
            log.record(connection, sql)
            return delegate.step()
        }
    }

    companion object {
        private const val LATE_PLAY_MS = FixtureConstants.CLOCK_MS + 60_000
        private const val OBSERVE_TIMEOUT_MS = 10_000L
        private const val SETTLE_MS = 300L
        private const val READERS = 3
        private const val READS = 20
        private val catalog: FixtureCatalog = FixtureGenerator.generate()
        private lateinit var outputDir: File
        private lateinit var pristineFile: File

        @BeforeClass
        @JvmStatic
        fun generate() {
            outputDir = Files.createTempDirectory("reset-fixture").toFile()
            FixtureDatabaseWriter.write(catalog, outputDir)
            pristineFile = File(Files.createTempDirectory("reset-pristine").toFile(), "user-content-copy")
        }
    }
}
