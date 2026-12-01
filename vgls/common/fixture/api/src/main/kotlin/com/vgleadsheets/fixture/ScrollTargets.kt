package com.vgleadsheets.fixture

/**
 * What the scroll Scenarios aim at, derived from the [FixtureCatalog] so that a change to the generator
 * moves the benchmark with it instead of leaving a hard-coded id pointing at a short list.
 */
object ScrollTargets {
    /** A game's detail screen needs at least this many songs to be taller than a phone. */
    const val MIN_SCROLLING_SONGS = 12

    /** A list screen needs at least this many rows. */
    const val MIN_SCROLLING_ROWS = 50

    /** The game with the most songs; the lowest id wins a tie. */
    fun gameWithMostSongs(catalog: FixtureCatalog): Long {
        val counts = catalog.songs.groupingBy { it.gameId }.eachCount()
        val best = counts.entries.sortedWith(compareBy({ -it.value }, { it.key })).first()
        require(best.value >= MIN_SCROLLING_SONGS) {
            "The biggest game has ${best.value} songs; a scrolling Scenario needs $MIN_SCROLLING_SONGS"
        }
        return best.key
    }
}
