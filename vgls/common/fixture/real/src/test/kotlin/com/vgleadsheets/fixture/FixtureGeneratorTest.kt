package com.vgleadsheets.fixture

import com.vgleadsheets.fixture.FixtureConstants.CLOCK_MS
import com.vgleadsheets.fixture.FixtureConstants.MS_PER_DAY
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FixtureGeneratorTest {
    private val catalog = FixtureGenerator.generate()

    @Test
    fun hasTheRealCatalogsCounts() {
        assertEquals(626, catalog.games.size)
        assertEquals(487, catalog.composers.size)
        assertEquals(1674, catalog.songs.size)
    }

    @Test
    fun pageCountsAverageAboutOnePointFourAndNeverExceedSix() {
        val counts = catalog.songs.flatMap { listOf(it.pageCount, it.altPageCount, it.lyricPageCount) }
        assertTrue(counts.all { it in 0..6 })
        assertTrue(catalog.songs.all { it.pageCount in 1..6 })
        val average = catalog.songs.map { it.pageCount }.average()
        assertTrue("average $average", average in 1.3..1.5)
        assertEquals(6, catalog.songs.maxOf { it.pageCount })
    }

    @Test
    fun everyGameAndComposerHasSongsAndEverySongHasBoth() {
        val gameIds = catalog.games.map { it.id }.toSet()
        val composerIds = catalog.composers.map { it.id }.toSet()
        assertEquals(gameIds, catalog.songs.map { it.gameId }.toSet())
        assertEquals(composerIds, catalog.songs.flatMap { it.composerIds }.toSet())
        assertTrue(catalog.songs.all { it.composerIds.isNotEmpty() && it.composerIds.distinct() == it.composerIds })
        assertTrue(catalog.songs.all { song -> song.tagValueIds.all { id -> catalog.tagValues.any { it.id == id } } })
    }

    @Test
    fun someGamesAndComposersHaveEnoughSongsToScroll() {
        assertTrue(catalog.songs.groupBy { it.gameId }.values.maxOf { it.size } >= 20)
        assertTrue(catalog.songs.flatMap { s -> s.composerIds }.groupingBy { it }.eachCount().values.max() >= 20)
    }

    @Test
    fun filenamesAndIdsAreUnique() {
        assertEquals(catalog.songs.size, catalog.songs.map { it.filename }.toSet().size)
        assertEquals(catalog.games.size, catalog.games.map { it.name }.toSet().size)
        assertEquals(catalog.composers.size, catalog.composers.map { it.name }.toSet().size)
    }

    @Test
    fun everyKindOfSupportingRowExists() {
        assertTrue(catalog.games.any { it.aliases.isNotEmpty() })
        assertTrue(catalog.composers.any { it.aliases.isNotEmpty() })
        assertTrue(catalog.songs.any { it.aliases.isNotEmpty() })
        assertTrue(catalog.songs.any { it.hasVocals && it.lyricPageCount > 0 })
        assertTrue(catalog.songs.any { it.altPageCount > 0 })
        assertTrue(catalog.games.any { it.igdbImageId != null } && catalog.games.any { it.igdbImageId == null })
        assertTrue(catalog.composers.any { it.metadataPhotoUrl != null })
        assertTrue(catalog.favoriteSongIds.isNotEmpty() && catalog.favoriteGameIds.isNotEmpty())
        assertTrue(catalog.favoriteComposerIds.isNotEmpty() && catalog.searches.isNotEmpty())
    }

    @Test
    fun singlePlaysAreRecentAndRepeatedPlaysAreOlderThanTheMinimumAge() {
        val playsBySong = catalog.plays.groupBy { it.songId }
        val singles = playsBySong.filterValues { it.size == 1 }.values.flatten()
        val repeated = playsBySong.filterValues { it.size > 1 }

        assertTrue(singles.size >= 5)
        assertTrue(singles.all { CLOCK_MS - it.timeMs in 0 until FixtureConstants.RECENT_WINDOW_DAYS * MS_PER_DAY })
        assertTrue(repeated.size >= 20)
        assertTrue(
            repeated.values.flatten().all {
                CLOCK_MS - it.timeMs > FixtureConstants.MOST_PLAYED_MINIMUM_AGE_DAYS * MS_PER_DAY
            }
        )
        assertEquals(catalog.plays.sortedBy { it.timeMs }, catalog.plays)
    }

    @Test
    fun mostPlayedGamesAndComposersAreNeverRecentlyPlayed() {
        val songs = catalog.songsById
        val recentLimit = CLOCK_MS - FixtureConstants.MOST_PLAYED_MINIMUM_AGE_DAYS * MS_PER_DAY

        fun check(keysOf: (FixtureSong) -> List<Long>) {
            val stats = catalog.plays
                .flatMap { play -> keysOf(songs.getValue(play.songId)).map { it to play.timeMs } }
                .groupBy({ it.first }, { it.second })
            val top = stats.entries.sortedByDescending { it.value.size }.take(10)
            assertTrue(top.all { it.value.size > 1 })
            assertTrue(top.all { entry -> entry.value.max() < recentLimit })
        }
        check { listOf(it.gameId) }
        check { it.composerIds }
    }

    @Test
    fun enoughNonDifficultyTagValuesAreHeavilyPlayed() {
        val difficultyIds = catalog.tagValues.filter { it.tagKeyId == 1L }.map { it.id }.toSet()
        val counts = catalog.plays
            .flatMap { catalog.songsById.getValue(it.songId).tagValueIds }
            .groupingBy { it }.eachCount()
        assertTrue(counts.count { (id, count) -> id !in difficultyIds && count > 4 } >= 5)
    }

    @Test
    fun generatingAgainGivesTheSameContentAndHash() {
        val again = FixtureGenerator.generate()
        assertEquals(catalog, again)
        assertEquals(catalog.hash, again.hash)
    }

    @Test
    fun hashChangesWhenContentOrSeedOrClockChanges() {
        val edited = catalog.copy(songs = catalog.songs.mapIndexed { i, s -> if (i == 0) s.copy(pageCount = 2) else s })
        assertNotEquals(catalog.hash, edited.hash)
        assertNotEquals(catalog.hash, FixtureGenerator.generate(seed = 1).hash)
        assertNotEquals(catalog.hash, catalog.copy(clockMs = CLOCK_MS + 1).hash)
    }

    @Test
    fun hashIsStableAcrossLocales() {
        val previous = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.forLanguageTag("tr-TR"))
            assertEquals(catalog.hash, FixtureGenerator.generate().hash)
        } finally {
            java.util.Locale.setDefault(previous)
        }
    }
}
