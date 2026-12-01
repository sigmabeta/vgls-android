package com.vgleadsheets.fixture

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentMap

data class FixtureGame(
    val id: Long,
    val name: String,
    /** IGDB cover id, or null for a game without art. */
    val igdbImageId: String?,
    val hasVocalSongs: Boolean,
    val aliases: List<String>,
)

data class FixtureComposer(
    val id: Long,
    val name: String,
    val metadataPhotoUrl: String?,
    val hasVocalSongs: Boolean,
    val aliases: List<String>,
)

data class FixtureTagKey(
    val id: Long,
    val name: String,
)

data class FixtureTagValue(
    val id: Long,
    val tagKeyId: Long,
    val name: String,
)

data class FixtureSong(
    val id: Long,
    val name: String,
    /** Names the song's sheet files; unique, and stable for a given seed. */
    val filename: String,
    val gameId: Long,
    val composerIds: List<Long>,
    val tagValueIds: List<Long>,
    val pageCount: Int,
    val altPageCount: Int,
    val lyricPageCount: Int,
    val hasVocals: Boolean,
    val lastModifiedMs: Long,
    val aliases: List<String>,
)

data class FixturePlay(
    val songId: Long,
    val timeMs: Long,
)

data class FixtureSearch(
    val query: String,
    val timeMs: Long,
)

/**
 * Everything the Fixture contains, in model terms. Lists are in canonical order (ascending id; plays
 * oldest first). Database writing and file generation both start from this.
 */
data class FixtureCatalog(
    val seed: Long,
    val clockMs: Long,
    val games: List<FixtureGame>,
    val composers: List<FixtureComposer>,
    val songs: List<FixtureSong>,
    val tagKeys: List<FixtureTagKey>,
    val tagValues: List<FixtureTagValue>,
    val plays: List<FixturePlay>,
    val searches: List<FixtureSearch>,
    val favoriteSongIds: List<Long>,
    val favoriteGameIds: List<Long>,
    val favoriteComposerIds: List<Long>,
) {
    val songsById: Map<Long, FixtureSong> by lazy { songs.associateBy { it.id } }

    /**
     * Values other modules derive from this catalog (the hash, the files), kept so each is computed
     * once. Not part of the catalog's equality; see `FixtureCatalog.hash` and `.files` in `:fixture:real`.
     */
    val derived: ConcurrentMap<String, Any> = ConcurrentHashMap()
}
