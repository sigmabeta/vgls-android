package com.vgleadsheets.fixture.paging

import com.vgleadsheets.fixture.FixtureConstants
import com.vgleadsheets.fixture.FixtureGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class SheetPagingTest {
    private val catalog = FixtureGenerator.generate()

    @Test
    fun picksTheLowestIdSongWithTheMaximumPageCount() {
        val song = catalog.firstSongWithPageCount(FixtureConstants.MAX_PAGE_COUNT)

        assertEquals(FixtureConstants.MAX_PAGE_COUNT, song.pageCount)
        val earlier = catalog.songs.takeWhile { it.id != song.id }
        assertTrue(earlier.none { it.pageCount == FixtureConstants.MAX_PAGE_COUNT })
    }

    @Test
    fun theChosenSongIsTheSameOnEveryGeneration() {
        val again = FixtureGenerator.generate().firstSongWithPageCount(FixtureConstants.MAX_PAGE_COUNT)

        assertEquals(catalog.firstSongWithPageCount(FixtureConstants.MAX_PAGE_COUNT).id, again.id)
    }

    @Test
    fun failsLoudlyWhenNoSongHasThatManyPages() {
        val noBigSongs = catalog.copy(songs = catalog.songs.map { it.copy(pageCount = 1) })

        assertThrows(IllegalStateException::class.java) {
            noBigSongs.firstSongWithPageCount(FixtureConstants.MAX_PAGE_COUNT)
        }
    }

    @Test
    fun theFirstPageDescriptionMatchesTheViewersLabel() {
        val pattern = firstPageDescription()

        assertTrue(pattern.matcher("Some Song from Some Game, page 1").matches())
        assertFalse(pattern.matcher("Some Song from Some Game, page 2").matches())
        assertFalse(pattern.matcher("Some Song from Some Game, page 10").matches())
    }

    @Test
    fun controlsCountAsHiddenOnlyAfterTheBarsStayGoneLongEnough() {
        val gate = ViewerControlsGate(barsGoneMs = 1_500, patienceMs = 4_000, pollGapMs = 1_000)

        assertFalse(gate.observe(nowMs = 0, barsHidden = true))
        assertFalse(gate.observe(nowMs = 800, barsHidden = true))
        assertTrue(gate.observe(nowMs = 1_600, barsHidden = true))
    }

    @Test
    fun barsComingBackRestartTheWait() {
        val gate = ViewerControlsGate(barsGoneMs = 1_500, patienceMs = 4_000, pollGapMs = 1_000)

        gate.observe(nowMs = 0, barsHidden = true)
        gate.observe(nowMs = 800, barsHidden = false)
        assertFalse(gate.observe(nowMs = 1_600, barsHidden = true))
        assertFalse(gate.observe(nowMs = 2_400, barsHidden = true))
        assertTrue(gate.observe(nowMs = 3_200, barsHidden = true))
    }

    @Test
    fun whenTheBarsNeverReadAsHiddenItFallsBackToTheTimerAfterPatience() {
        val gate = ViewerControlsGate(barsGoneMs = 1_500, patienceMs = 4_000, pollGapMs = 1_000)

        val readings = (0..4_000 step 500).map { gate.observe(nowMs = it.toLong(), barsHidden = false) }

        assertEquals(List(8) { false } + List(1) { true }, readings)
    }

    @Test
    fun aLongGapBetweenPollsIsANewIterationNotAContinuedWait() {
        val gate = ViewerControlsGate(barsGoneMs = 1_500, patienceMs = 4_000, pollGapMs = 1_000)
        gate.observe(nowMs = 0, barsHidden = true)
        assertFalse(gate.observe(nowMs = 900, barsHidden = true))
        assertTrue(gate.observe(nowMs = 1_700, barsHidden = true))

        // The next iteration polls again much later: the old "hidden since" must not carry over.
        assertFalse(gate.observe(nowMs = 60_000, barsHidden = true))
        assertFalse(gate.observe(nowMs = 60_800, barsHidden = true))
        assertTrue(gate.observe(nowMs = 61_600, barsHidden = true))
    }

    @Test
    fun aPositionShowsTheSheetPageItsDescriptionNames() {
        val position = listOf("Some Song from Some Game, page 3@0,0")

        assertTrue(position.showsSheetPage(3))
        assertFalse(position.showsSheetPage(2))
        assertFalse(position.showsSheetPage(13))
    }

    @Test
    fun aPositionShowingSeveralPagesNamesEachOfThem() {
        val position = listOf("A from B, page 1@-300,0", "A from B, page 2@500,0")

        assertTrue(position.showsSheetPage(1))
        assertTrue(position.showsSheetPage(2))
        assertFalse(position.showsSheetPage(3))
    }

    @Test
    fun pageNumbersInTheTitleDoNotCount() {
        val position = listOf("Level 3, page 9 from Game, page 1@0,0")

        assertTrue(position.showsSheetPage(1))
        assertFalse(position.showsSheetPage(9))
    }
}
