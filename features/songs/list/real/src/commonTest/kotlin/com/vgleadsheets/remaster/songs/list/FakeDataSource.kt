package com.vgleadsheets.remaster.songs.list

import com.vgleadsheets.database.dao.SongAliasDataSource
import com.vgleadsheets.database.dao.SongDataSource
import com.vgleadsheets.database.source.AlternateSettingDataSource
import com.vgleadsheets.model.Song
import com.vgleadsheets.model.alias.SongAlias
import com.vgleadsheets.repository.SongRepository
import kotlinx.coroutines.flow.Flow

/** A data source that serves pages from [pages] and records each request as (offset to limit). */
class FakeDataSource(
    private val pages: (offset: Int, limit: Int) -> List<Song>,
) : SongDataSource {
    val requests = mutableListOf<Pair<Int, Int>>()

    override suspend fun getPage(limit: Int, offset: Int): List<Song> {
        requests += offset to limit
        return pages(offset, limit)
    }

    override fun getFavorites(): Flow<List<Song>> = unused()
    override fun searchByName(name: String): Flow<List<Song>> = unused()
    override fun getSongsForGame(gameId: Long): Flow<List<Song>> = unused()
    override suspend fun getSongsForGameSync(gameId: Long): List<Song> = unused()
    override fun getSongsForComposer(composerId: Long): Flow<List<Song>> = unused()
    override suspend fun getSongsForComposerSync(composerId: Long): List<Song> = unused()
    override fun getSongsForTagValue(tagValueId: Long): Flow<List<Song>> = unused()
    override suspend fun incrementPlayCount(songId: Long) = unused()
    override suspend fun toggleFavorite(songId: Long) = unused()
    override suspend fun toggleOffline(songId: Long) = unused()
    override suspend fun setLastDownloaded(songId: Long, timestamp: Long) = unused()
    override fun getHighestId(): Flow<Long> = unused()
    override fun getOneById(id: Long): Flow<Song> = unused()
    override suspend fun getOneByIdSync(id: Long): Song = unused()
    override fun getAll(): Flow<List<Song>> = unused()
    override suspend fun remove(ids: List<Long>) = unused()
    override suspend fun insert(models: List<Song>) = unused()
    override suspend fun nukeTable() = unused()
}

fun repository(source: FakeDataSource) = SongRepository(source, FakeAliases, FakeAlternates)

private object FakeAliases : SongAliasDataSource {
    override fun searchByName(name: String): Flow<List<SongAlias>> = unused()
    override fun getAliasesForSong(songId: Long): Flow<List<SongAlias>> = unused()
    override fun getOneById(id: Long): Flow<SongAlias> = unused()
    override suspend fun getOneByIdSync(id: Long): SongAlias = unused()
    override fun getAll(): Flow<List<SongAlias>> = unused()
    override suspend fun remove(ids: List<Long>) = unused()
    override suspend fun insert(models: List<SongAlias>) = unused()
    override suspend fun nukeTable() = unused()
}

private object FakeAlternates : AlternateSettingDataSource {
    override suspend fun toggleAlternate(id: Long) = unused()
    override fun isAlternateSelected(id: Long): Flow<Boolean> = unused()
}

fun rows(first: Int, count: Int) = (first until first + count).map { id ->
    Song(
        id = id.toLong(),
        name = "Song $id",
        filename = "song-$id",
        gameId = 1L,
        gameName = "Game",
        game = null,
        hasVocals = false,
        pageCount = 1,
        altPageCount = 0,
        lyricPageCount = 0,
        composers = null,
        playCount = 0,
        isFavorite = false,
        isAvailableOffline = false,
        isAltSelected = false,
        lastModifiedOnServer = 0L,
        lastDownloaded = 0L,
    )
}

private fun unused(): Nothing = error("not used by the list screen")
