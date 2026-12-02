package com.vgleadsheets.remaster.games.list

import com.vgleadsheets.database.dao.GameDataSource
import com.vgleadsheets.model.Game
import com.vgleadsheets.repository.GameRepository
import kotlinx.coroutines.flow.Flow

/** A data source that serves pages from [pages] and records each request as (offset to limit). */
class FakeDataSource(
    private val pages: (offset: Int, limit: Int) -> List<Game>,
) : GameDataSource {
    val requests = mutableListOf<Pair<Int, Int>>()

    override suspend fun getPage(limit: Int, offset: Int): List<Game> {
        requests += offset to limit
        return pages(offset, limit)
    }

    override fun getFavorites(): Flow<List<Game>> = unused()
    override fun getMostSongsGames(): Flow<List<Game>> = unused()
    override fun getByIdList(ids: List<Long>): Flow<List<Game>> = unused()
    override fun searchByName(name: String): Flow<List<Game>> = unused()
    override suspend fun incrementSheetsPlayed(gameId: Long) = unused()
    override suspend fun toggleFavorite(gameId: Long) = unused()
    override suspend fun toggleOffline(gameId: Long) = unused()
    override fun getHighestId(): Flow<Long> = unused()
    override suspend fun replaceIgdbImageIds(imageIdByGameId: Map<Long, String>) = unused()
    override suspend fun hasIgdbImage(): Boolean = unused()
    override fun getOneById(id: Long): Flow<Game> = unused()
    override suspend fun getOneByIdSync(id: Long): Game = unused()
    override fun getAll(): Flow<List<Game>> = unused()
    override suspend fun remove(ids: List<Long>) = unused()
    override suspend fun insert(models: List<Game>) = unused()
    override suspend fun nukeTable() = unused()
}

fun repository(source: FakeDataSource) = GameRepository(source)

fun rows(first: Int, count: Int) = (first until first + count).map { id ->
    Game(
        id = id.toLong(),
        name = "Game $id",
        songs = null,
        hasVocalSongs = false,
        songCount = 1,
        photoUrl = null,
        sheetsPlayed = 0,
        isFavorite = false,
        isAvailableOffline = false,
    )
}

private fun unused(): Nothing = error("not used by the list screen")
