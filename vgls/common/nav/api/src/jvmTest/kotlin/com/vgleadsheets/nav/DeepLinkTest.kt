package com.vgleadsheets.nav

import net.sigmabeta.sage.nav.ArgType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DeepLinkTest {
    /**
     * Link text for every destination, or null for those a link cannot open. Closed set:
     * [everyDestinationIsLinkableOrJustified] fails when a destination is added without an entry.
     */
    private val linkTextFor: Map<Destination, String?> = mapOf(
        Destination.HOME to "home",
        Destination.BROWSE to "browse",
        Destination.SEARCH to "search",
        Destination.MENU to "menu",
        Destination.PART_PICKER to "parts",
        Destination.GAME_DETAIL to "games/7",
        Destination.GAMES_LIST to "games",
        Destination.COMPOSER_DETAIL to "composers/7",
        Destination.COMPOSERS_LIST to "composers",
        Destination.SONG_VIEWER to "songs/viewer/7/9",
        Destination.SONG_DETAIL to "songs/7",
        Destination.SONGS_LIST to "songs",
        Destination.DIFFICULTY_LIST to "difficulties",
        Destination.DIFFICULTY_VALUES_LIST to "difficulties/7",
        Destination.TAGS_LIST to "tags",
        Destination.TAGS_VALUES_LIST to "tags/7",
        Destination.TAGS_VALUES_SONG_LIST to "tags/value/7",
        Destination.FAVORITES to "favorites",
        Destination.LICENSES to "licenses",
        Destination.UPDATES to "updates",
        Destination.OFFLINE to "offline",
        Destination.OFFLINE_UPDATES to "offline/updates",
        // A "nowhere" marker, not a screen: there is nothing to open.
        Destination.NONE to null,
    )

    @Test
    fun everyDestinationIsLinkableOrJustified() {
        assertEquals(Destination.entries.toSet(), linkTextFor.keys)
        assertEquals(linkTextFor.filterValues { it != null }.keys, DeepLink.linkable)
    }

    @Test
    fun everyLinkableDestinationParsesToItsRoute() {
        linkTextFor.forEach { (dest, route) ->
            if (route != null) {
                assertEquals("link for $dest", route, DeepLink.parse("vgleadsheets://$route"))
            }
        }
    }

    @Test
    fun routeBuildersRoundTrip() {
        DeepLink.linkable.forEach { dest ->
            val route = when (dest.argType) {
                ArgType.NONE -> dest.noArgs()
                ArgType.LONG -> dest.forId(42)
                else -> dest.forTwoArgs(42, 0)
            }
            assertEquals("round trip for $dest", route, DeepLink.parse("vgleadsheets://$route"))
        }
    }

    @Test
    fun noneIsNotATarget() {
        assertNull(DeepLink.parse("vgleadsheets://none"))
    }

    @Test
    fun schemeIsCaseInsensitiveButRouteIsNot() {
        assertEquals("games/7", DeepLink.parse("VGLeadSheets://games/7"))
        assertEquals("home", DeepLink.parse("VGLEADSHEETS://home"))
        assertNull(DeepLink.parse("vgleadsheets://Games/7"))
    }

    @Test
    fun otherSchemesYieldNothing() {
        listOf(
            "https://games/7",
            "http://www.vgleadsheets.com/games/7",
            "vgleadsheets:games/7",
            "vgleadsheets:/games/7",
            "xvgleadsheets://games/7",
            "games/7",
            "",
            "vgleadsheets",
        ).forEach { assertNull(it, DeepLink.parse(it)) }
    }

    @Test
    fun unknownOrIncompleteRoutesYieldNothing() {
        listOf(
            "vgleadsheets://",
            "vgleadsheets://nowhere",
            "vgleadsheets://games/7/extra",
            "vgleadsheets://home/1",
            "vgleadsheets://songs/viewer",
            "vgleadsheets://songs/viewer/7",
            "vgleadsheets://songs/viewer/7/9/1",
            "vgleadsheets://tags/value",
            "vgleadsheets://tags/value/7/1",
            "vgleadsheets://offline/updates/1",
        ).forEach { assertNull(it, DeepLink.parse(it)) }
    }

    @Test
    fun malformedIdsYieldNothing() {
        listOf(
            "vgleadsheets://games/abc",
            "vgleadsheets://games/0",
            "vgleadsheets://games/-1",
            "vgleadsheets://games/+1",
            "vgleadsheets://games/1.5",
            "vgleadsheets://games/ 7",
            "vgleadsheets://games/7 ",
            "vgleadsheets://games/9223372036854775808",
            "vgleadsheets://games/99999999999999999999",
            "vgleadsheets://games/٧",
            "vgleadsheets://songs/viewer/abc/1",
            "vgleadsheets://songs/viewer/7/abc",
            "vgleadsheets://songs/viewer/7/-1",
            "vgleadsheets://songs/viewer/7/2147483648",
            "vgleadsheets://songs/viewer/0/1",
        ).forEach { assertNull(it, DeepLink.parse(it)) }
    }

    @Test
    fun largestLongIdIsAccepted() {
        assertEquals("games/9223372036854775807", DeepLink.parse("vgleadsheets://games/9223372036854775807"))
    }

    @Test
    fun idsAreRenderedCanonically() {
        assertEquals("games/7", DeepLink.parse("vgleadsheets://games/007"))
    }

    @Test
    fun viewerPageMayBeZero() {
        assertEquals("songs/viewer/7/0", DeepLink.parse("vgleadsheets://songs/viewer/7/0"))
    }

    @Test
    fun queryFragmentEmptySegmentsAndWhitespaceYieldNothing() {
        listOf(
            "vgleadsheets://games/7?x=1",
            "vgleadsheets://games?x=1",
            "vgleadsheets://games/7#top",
            "vgleadsheets://games/",
            "vgleadsheets://games//7",
            "vgleadsheets:///games/7",
            "vgleadsheets://games /7",
            "vgleadsheets://home\n",
            " vgleadsheets://home",
        ).forEach { assertNull(it, DeepLink.parse(it)) }
    }
}
