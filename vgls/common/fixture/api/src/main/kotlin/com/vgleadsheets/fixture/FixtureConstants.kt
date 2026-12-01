package com.vgleadsheets.fixture

/**
 * The fixed inputs of the Fixture. Benchmark code reads [CLOCK_MS] so that "now" is the same on every
 * run and Home's age windows land on the same history.
 */
object FixtureConstants {
    const val SEED = 24301L

    /** 2026-03-15T12:00:00Z. */
    const val CLOCK_MS = 1_773_576_000_000L

    const val GAME_COUNT = 626
    const val COMPOSER_COUNT = 487
    const val SONG_COUNT = 1674

    const val MAX_PAGE_COUNT = 6

    /**
     * Every generated game name ends with one of these, so a benchmark can tell game art on screen from
     * the app's own labels without knowing a name. Order matters: the generator indexes into it.
     */
    val GAME_NAME_SUFFIXES = listOf(
        "Quest", "Legends", "Tactics", "Odyssey", "Rising", "Frontier", "Chronicles", "Kingdom", "Racers",
        "Blast", "Saga", "Tales", "Island", "Heroes", "Arena", "Dungeon", "Skies", "Tide", "Forge", "Wanderers",
    )

    const val MS_PER_HOUR = 3_600_000L
    const val MS_PER_DAY = 24 * MS_PER_HOUR

    /** Single plays are never older than this, relative to [CLOCK_MS]. */
    const val RECENT_WINDOW_DAYS = 2

    /** Home's most-played lists need every listed item's latest play to be at least this old. */
    const val MOST_PLAYED_MINIMUM_AGE_DAYS = 3

    /** Repeated plays are spread over this many days before the clock, starting at the minimum age + 1. */
    const val OLDEST_PLAY_DAYS = 90

    /** The Vocals part: a song's sheet for it follows its lyric page count. */
    const val VOCALS_PART = "Vocals"

    /** Every part a sheet can be requested for, as the downloader names them. */
    val SHEET_PARTS = listOf("C", "Bb", "Eb", "F", "G", "Alto", "Bass", VOCALS_PART)

    /** An IGDB cover URL at any size; group 1 is the image id. The app requests these, so the Fixture serves them. */
    val IGDB_URL = Regex("""https://images\.igdb\.com/igdb/image/upload/t_[^/]+/([A-Za-z0-9_-]+)\.[a-z]+""")

    const val CATALOG_DATABASE_NAME = "vgls-database"
    const val USER_CONTENT_DATABASE_NAME = "user-content-database"
    const val MANIFEST_NAME = "fixture-manifest.json"

    /** Difficulty is a tag key whose values are the numbers 0 through 5. */
    const val DIFFICULTY_TAG_KEY = "Difficulty"
}
