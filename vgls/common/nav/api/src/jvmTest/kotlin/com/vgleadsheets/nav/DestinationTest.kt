package com.vgleadsheets.nav

import net.sigmabeta.sage.nav.ArgType
import org.junit.Assert.assertEquals
import org.junit.Test

class DestinationTest {
    /**
     * Route builder output for every destination. Closed set: [everyDestinationIsCovered] fails when
     * a destination is added to the enum without an entry here.
     */
    private val expected: Map<Destination, Pair<String, String>> = mapOf(
        Destination.HOME to ("home" to "home"),
        Destination.BROWSE to ("browse" to "browse"),
        Destination.SEARCH to ("search" to "search"),
        Destination.MENU to ("menu" to "menu"),
        Destination.PART_PICKER to ("parts" to "parts"),
        Destination.GAME_DETAIL to ("games/7" to "games/{argOne}"),
        Destination.GAMES_LIST to ("games" to "games"),
        Destination.COMPOSER_DETAIL to ("composers/7" to "composers/{argOne}"),
        Destination.COMPOSERS_LIST to ("composers" to "composers"),
        Destination.SONG_VIEWER to ("songs/viewer/7/9" to "songs/viewer/{argOne}/{argTwo}"),
        Destination.SONG_DETAIL to ("songs/7" to "songs/{argOne}"),
        Destination.SONGS_LIST to ("songs" to "songs"),
        Destination.DIFFICULTY_LIST to ("difficulties" to "difficulties"),
        Destination.DIFFICULTY_VALUES_LIST to ("difficulties/7" to "difficulties/{argOne}"),
        Destination.TAGS_LIST to ("tags" to "tags"),
        Destination.TAGS_VALUES_LIST to ("tags/7" to "tags/{argOne}"),
        Destination.TAGS_VALUES_SONG_LIST to ("tags/value/7" to "tags/value/{argOne}"),
        Destination.FAVORITES to ("favorites" to "favorites"),
        Destination.LICENSES to ("licenses" to "licenses"),
        Destination.UPDATES to ("updates" to "updates"),
        Destination.OFFLINE to ("offline" to "offline"),
        Destination.OFFLINE_UPDATES to ("offline/updates" to "offline/updates"),
        Destination.NONE to ("none" to "none"),
    )

    @Test
    fun everyDestinationIsCovered() {
        assertEquals(Destination.entries.toSet(), expected.keys)
    }

    @Test
    fun builtRouteMatchesArgType() {
        Destination.entries.forEach { dest ->
            val built = when (dest.argType) {
                ArgType.NONE -> dest.noArgs()
                ArgType.LONG -> dest.forId(7)
                ArgType.TWO -> dest.forTwoArgs(7, 9)
                else -> error("Unhandled arg type ${dest.argType} for $dest")
            }
            assertEquals("route for $dest", expected.getValue(dest).first, built)
        }
    }

    @Test
    fun templateMatchesExpected() {
        Destination.entries.forEach { dest ->
            assertEquals("template for $dest", expected.getValue(dest).second, dest.template())
        }
    }
}
