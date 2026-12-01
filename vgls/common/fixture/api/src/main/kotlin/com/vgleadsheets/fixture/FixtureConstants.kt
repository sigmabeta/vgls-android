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

    const val MS_PER_HOUR = 3_600_000L
    const val MS_PER_DAY = 24 * MS_PER_HOUR

    /** Single plays are never older than this, relative to [CLOCK_MS]. */
    const val RECENT_WINDOW_DAYS = 2

    /** Home's most-played lists need every listed item's latest play to be at least this old. */
    const val MOST_PLAYED_MINIMUM_AGE_DAYS = 3

    /** Repeated plays are spread over this many days before the clock, starting at the minimum age + 1. */
    const val OLDEST_PLAY_DAYS = 90

    const val CATALOG_DATABASE_NAME = "vgls-database"
    const val USER_CONTENT_DATABASE_NAME = "user-content-database"
    const val MANIFEST_NAME = "fixture-manifest.json"

    /** Difficulty is a tag key whose values are the numbers 0 through 5. */
    const val DIFFICULTY_TAG_KEY = "Difficulty"
}
