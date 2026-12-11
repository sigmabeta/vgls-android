package com.vgleadsheets.remaster.composers.list

import com.vgleadsheets.database.dao.ComposerDataSource
import com.vgleadsheets.model.Composer
import com.vgleadsheets.model.ComposerPhoto
import com.vgleadsheets.model.relation.SongComposerRelation
import com.vgleadsheets.repository.ComposerRepository
import kotlinx.coroutines.flow.Flow

/** A data source that serves pages from [pages] and records each request as (offset to limit). */
class FakeDataSource(
    private val pages: (offset: Int, limit: Int) -> List<Composer>,
) : ComposerDataSource {
    val requests = mutableListOf<Pair<Int, Int>>()

    override suspend fun getPage(limit: Int, offset: Int): List<Composer> {
        requests += offset to limit
        return pages(offset, limit)
    }

    override fun getFavorites(): Flow<List<Composer>> = unused()
    override fun getMostSongsComposers(): Flow<List<Composer>> = unused()
    override fun getByIdList(ids: List<Long>): Flow<List<Composer>> = unused()
    override fun searchByName(name: String): Flow<List<Composer>> = unused()
    override suspend fun insertRelations(relations: List<SongComposerRelation>) = unused()
    override fun getComposersForSong(songId: Long): Flow<List<Composer>> = unused()
    override suspend fun getComposersForSongSync(songId: Long): List<Composer> = unused()
    override suspend fun incrementSheetsPlayed(composerId: Long) = unused()
    override suspend fun toggleFavorite(composerId: Long) = unused()
    override suspend fun toggleOffline(composerId: Long) = unused()
    override fun getHighestId(): Flow<Long> = unused()
    override suspend fun replaceMetadataPhotos(photoByComposerId: Map<Long, ComposerPhoto>) = unused()
    override suspend fun hasMetadataPhoto(): Boolean = unused()
    override fun getOneById(id: Long): Flow<Composer> = unused()
    override suspend fun getOneByIdSync(id: Long): Composer = unused()
    override fun getAll(): Flow<List<Composer>> = unused()
    override suspend fun remove(ids: List<Long>) = unused()
    override suspend fun insert(models: List<Composer>) = unused()
    override suspend fun nukeTable() = unused()
}

fun repository(source: FakeDataSource) = ComposerRepository(source)

fun rows(first: Int, count: Int) = (first until first + count).map { id ->
    Composer(
        id = id.toLong(),
        name = "Composer $id",
        songs = null,
        songCount = 1,
        photoUrl = null,
        hasVocalSongs = false,
        sheetsPlayed = 0,
        isFavorite = false,
        isAvailableOffline = false,
    )
}

private fun unused(): Nothing = error("not used by the list screen")
