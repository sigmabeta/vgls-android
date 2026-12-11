package com.vgleadsheets.fixture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScrollTargetsTest {
    private val catalog = FixtureGenerator.generate()

    @Test
    fun gameDetailTargetIsTheGameWithTheMostSongs() {
        val counts = catalog.songs.groupingBy { it.gameId }.eachCount()
        val target = ScrollTargets.gameWithMostSongs(catalog)

        assertEquals(counts.values.max(), counts.getValue(target))
    }

    @Test
    fun gameDetailTargetHasEnoughSongsToScrollAndTiesGoToTheLowestId() {
        val target = ScrollTargets.gameWithMostSongs(catalog)

        assertTrue(catalog.songs.count { it.gameId == target } >= ScrollTargets.MIN_SCROLLING_SONGS)
        val tied = catalog.songs.groupingBy { it.gameId }.eachCount().let { counts ->
            counts.filterValues { it == counts.getValue(target) }.keys
        }
        assertEquals(tied.min(), target)
    }

    @Test
    fun everyListScreenHasMoreThanOneScreenOfRows() {
        // A phone shows about 8 song rows, 6 grid rows of 2-3 covers and a few composers per screen.
        assertTrue(catalog.games.size >= ScrollTargets.MIN_SCROLLING_ROWS)
        assertTrue(catalog.songs.size >= ScrollTargets.MIN_SCROLLING_ROWS)
        assertTrue(catalog.composers.size >= ScrollTargets.MIN_SCROLLING_ROWS)
    }

    @Test(expected = IllegalArgumentException::class)
    fun aCatalogWithoutAScrollableGameIsRefused() {
        val small = catalog.copy(songs = catalog.songs.take(5))
        ScrollTargets.gameWithMostSongs(small)
    }
}
