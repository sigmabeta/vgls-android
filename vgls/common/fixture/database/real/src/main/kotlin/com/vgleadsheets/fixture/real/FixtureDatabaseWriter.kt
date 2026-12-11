package com.vgleadsheets.fixture.real

import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.vgleadsheets.database.android.DatabaseVersions
import com.vgleadsheets.database.android.UserContentDatabase
import com.vgleadsheets.database.android.UserContentDatabaseVersions
import com.vgleadsheets.database.android.VglsDatabase
import com.vgleadsheets.database.android.enitity.ComposerAliasEntity
import com.vgleadsheets.database.android.enitity.ComposerEntity
import com.vgleadsheets.database.android.enitity.FavoriteComposerEntity
import com.vgleadsheets.database.android.enitity.FavoriteGameEntity
import com.vgleadsheets.database.android.enitity.FavoriteSongEntity
import com.vgleadsheets.database.android.enitity.GameAliasEntity
import com.vgleadsheets.database.android.enitity.GameEntity
import com.vgleadsheets.database.android.enitity.SearchHistoryEntryEntity
import com.vgleadsheets.database.android.enitity.SongAliasEntity
import com.vgleadsheets.database.android.enitity.SongEntity
import com.vgleadsheets.database.android.enitity.SongHistoryEntryEntity
import com.vgleadsheets.database.android.enitity.TagKeyEntity
import com.vgleadsheets.database.android.enitity.TagValueEntity
import com.vgleadsheets.database.android.enitity.TimeEntity
import com.vgleadsheets.database.android.join.SongComposerJoin
import com.vgleadsheets.database.android.join.SongTagValueJoin
import com.vgleadsheets.fixture.FixtureCatalog
import com.vgleadsheets.fixture.FixtureConstants
import com.vgleadsheets.model.time.TimeType
import kotlinx.coroutines.runBlocking
import java.io.File

/**
 * Writes a [FixtureCatalog] through the app's own Room databases (so the schema, identity hash and
 * user_version are exactly what Room on Android expects) using the bundled SQLite driver. Each file is
 * left as a single clean database: rollback-journal mode, closed, no -wal/-shm/-journal beside it.
 */
object FixtureDatabaseWriter {
    const val CATALOG_SCHEMA_VERSION = DatabaseVersions.ADDED_COMPOSER_PHOTOS
    const val USER_CONTENT_SCHEMA_VERSION = UserContentDatabaseVersions.ADDED_OFFLINE_GAMES

    fun write(catalog: FixtureCatalog, directory: File) {
        directory.mkdirs()
        File(directory, FixtureConstants.CATALOG_DATABASE_NAME).deleteDatabaseFiles()
        File(directory, FixtureConstants.USER_CONTENT_DATABASE_NAME).deleteDatabaseFiles()

        writeCatalog(catalog, File(directory, FixtureConstants.CATALOG_DATABASE_NAME))
        writeUserContent(catalog, File(directory, FixtureConstants.USER_CONTENT_DATABASE_NAME))
        FixtureManifest.write(catalog, File(directory, FixtureConstants.MANIFEST_NAME))
    }

    @Suppress("LongMethod")
    private fun writeCatalog(catalog: FixtureCatalog, file: File) = withDatabase<VglsDatabase>(file) { db ->
        val songCountByGame = catalog.songs.groupingBy { it.gameId }.eachCount()
        val songCountByComposer = catalog.songs.flatMap { it.composerIds }.groupingBy { it }.eachCount()
        val gameNamesById = catalog.games.associate { it.id to it.name }
        val tagKeyNamesById = catalog.tagKeys.associate { it.id to it.name }

        db.gameDao().insert(
            catalog.games.map {
                GameEntity(
                    id = it.id,
                    name = it.name,
                    hasVocalSongs = it.hasVocalSongs,
                    photoUrl = null,
                    songCount = songCountByGame.getOrDefault(it.id, 0),
                    sheetsPlayed = 0,
                    isFavorite = false,
                    isAvailableOffline = false,
                    igdbImageId = it.igdbImageId,
                )
            }
        )
        db.composerDao().insert(
            catalog.composers.map {
                ComposerEntity(
                    id = it.id,
                    name = it.name,
                    songCount = songCountByComposer.getOrDefault(it.id, 0),
                    hasVocalSongs = it.hasVocalSongs,
                    photoUrl = null,
                    sheetsPlayed = 0,
                    isFavorite = false,
                    isAvailableOffline = false,
                    metadataPhotoUrl = it.metadataPhotoUrl,
                )
            }
        )
        db.songDao().insert(
            catalog.songs.map {
                SongEntity(
                    id = it.id,
                    name = it.name,
                    filename = it.filename,
                    pageCount = it.pageCount,
                    altPageCount = it.altPageCount,
                    lyricPageCount = it.lyricPageCount,
                    gameName = gameNamesById.getValue(it.gameId),
                    game_id = it.gameId,
                    hasVocals = it.hasVocals,
                    playCount = 0,
                    isFavorite = false,
                    isAvailableOffline = false,
                    isAltSelected = false,
                    lastModifiedOnServer = it.lastModifiedMs,
                    lastDownloaded = 0,
                )
            }
        )
        db.composerDao().insertJoins(
            catalog.songs.flatMap { song -> song.composerIds.map { SongComposerJoin(song.id, it) } }
        )
        db.tagKeyDao().insert(catalog.tagKeys.map { TagKeyEntity(it.id, it.name) })
        db.tagValueDao().insert(
            catalog.tagValues.map { TagValueEntity(it.id, it.name, it.tagKeyId, tagKeyNamesById.getValue(it.tagKeyId)) }
        )
        db.tagValueDao().insertJoins(
            catalog.songs.flatMap { song -> song.tagValueIds.map { SongTagValueJoin(song.id, it) } }
        )
        db.gameAliasDao().insert(catalog.games.flatMap { g -> g.aliases.map { GameAliasEntity(g.id, it) } })
        db.composerAliasDao().insert(catalog.composers.flatMap { c -> c.aliases.map { ComposerAliasEntity(c.id, it) } })
        db.songAliasDao().insert(catalog.songs.flatMap { s -> s.aliases.map { SongAliasEntity(s.id, it) } })
        db.dbStatisticsDao().insert(TimeEntity(TimeType.LAST_VGLS_UPDATE.ordinal, catalog.clockMs))
        db.dbStatisticsDao().insert(TimeEntity(TimeType.LAST_DB_UPDATE.ordinal, catalog.clockMs))
    }

    /**
     * Replays the plays oldest first through the same increments the app's history repository does, so
     * the per-song, game, composer and tag-value counts are what real use would have produced.
     */
    private fun writeUserContent(catalog: FixtureCatalog, file: File) = withDatabase<UserContentDatabase>(file) { db ->
        val songs = catalog.songsById
        catalog.plays.forEach { play ->
            val song = songs.getValue(play.songId)
            db.songPlayCountDao().incrementPlayCount(song.id, play.timeMs)
            db.gamePlayCountDao().incrementPlayCount(song.gameId, play.timeMs)
            db.songHistoryEntryDao().insert(SongHistoryEntryEntity(songId = song.id, timeMs = play.timeMs))
            song.composerIds.forEach { db.composerPlayCountDao().incrementPlayCount(it, play.timeMs) }
            song.tagValueIds.forEach { db.tagValuePlayCountDao().incrementPlayCount(it, play.timeMs) }
        }
        catalog.searches.forEach {
            db.searchHistoryDao().insert(SearchHistoryEntryEntity(query = it.query, timeMs = it.timeMs))
        }
        catalog.favoriteSongIds.forEach { db.favoriteSongDao().insert(FavoriteSongEntity(it)) }
        catalog.favoriteGameIds.forEach { db.favoriteGameDao().insert(FavoriteGameEntity(it)) }
        catalog.favoriteComposerIds.forEach { db.favoriteComposerDao().insert(FavoriteComposerEntity(it)) }
    }

    private inline fun <reified T : RoomDatabase> withDatabase(file: File, crossinline block: suspend (T) -> Unit) {
        val db = Room.databaseBuilder<T>(name = file.absolutePath)
            .setDriver(BundledSQLiteDriver())
            // Rollback journal: nothing is left in a -wal file, so the output is one self-contained file.
            .setJournalMode(RoomDatabase.JournalMode.TRUNCATE)
            .build()
        try {
            runBlocking { block(db) }
        } finally {
            db.close()
        }
        // Room leaves its inter-process lock file, and TRUNCATE mode keeps an emptied journal; after a
        // clean close neither holds data, and shipping them would make the output more than one file.
        File("${file.path}.lck").delete()
        File("${file.path}-journal").let { journal ->
            check(journal.length() == 0L) { "${journal.name} still holds an uncommitted transaction" }
            journal.delete()
        }
        val walFiles = listOf("-wal", "-shm").map { File(file.path + it) }
        check(walFiles.none { it.exists() }) { "${file.name} left WAL files" }
    }

    private fun File.deleteDatabaseFiles() {
        listOf("", "-wal", "-shm", "-journal", ".lck").forEach { File(path + it).delete() }
    }
}
