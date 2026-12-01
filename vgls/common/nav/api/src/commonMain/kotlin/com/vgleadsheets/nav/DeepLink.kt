package com.vgleadsheets.nav

import net.sigmabeta.sage.nav.ArgType

/**
 * Turns link text (`vgleadsheets://<route>`) into one of the app's route strings, or nothing.
 *
 * The text after the scheme is a [Destination] route, so a link can open exactly the screens a
 * `screenForRoute` can build. The parser takes the raw string rather than a platform URI: in
 * `vgleadsheets://games/7` "games" is the URI authority, which platform parsers treat differently.
 *
 * Policy:
 * - The scheme matches case-insensitively; the route is case-sensitive, like route strings elsewhere.
 * - Query strings, fragments, empty segments (including a trailing slash), whitespace and extra
 *   segments are rejected rather than ignored.
 * - A first id must be a positive decimal number that fits in a Long; a viewer page is a decimal
 *   number from 0 that fits in an Int (it is a page index). No signs, no overflow.
 * - Ids are re-rendered from their parsed value, so `games/007` yields `games/7`.
 */
object DeepLink {
    const val SCHEME = "vgleadsheets"

    private const val PREFIX = "$SCHEME://"

    /**
     * Destinations a link cannot open. [Destination.NONE] is a "nowhere" marker, not a screen; the
     * viewer needs both of its arguments, which its own entry in [linkable] covers.
     */
    private val notLinkable = setOf(Destination.NONE)

    /** Every destination that can be the target of a link. */
    val linkable: Set<Destination> = Destination.entries.filterNot { it in notLinkable }.toSet()

    /** The route for [text], or null when [text] is not a link to a known screen. */
    fun parse(text: String): String? {
        if (!text.startsWith(PREFIX, ignoreCase = true)) return null
        val path = text.substring(PREFIX.length)
        if (path.isEmpty() || path.any { it == '?' || it == '#' || it.isWhitespace() }) return null

        val segments = path.split('/')
        if (segments.any { it.isEmpty() }) return null

        return linkable.firstNotNullOfOrNull { routeIfMatches(it, segments) }
    }

    private fun routeIfMatches(destination: Destination, segments: List<String>): String? {
        val nameSegments = destination.destName.split('/')
        val argCount = when (destination.argType) {
            ArgType.NONE -> 0
            ArgType.LONG -> 1
            ArgType.TWO -> 2
            else -> return null
        }
        if (segments.size != nameSegments.size + argCount) return null
        if (segments.take(nameSegments.size) != nameSegments) return null

        val args = segments.drop(nameSegments.size)
        return when (destination.argType) {
            ArgType.NONE -> destination.noArgs()

            ArgType.LONG -> parseId(args[0])?.let { destination.forId(it) }

            else -> {
                val id = parseId(args[0])
                val page = parsePage(args[1])
                if (id != null && page != null) destination.forTwoArgs(id, page) else null
            }
        }
    }

    private fun parseId(text: String): Long? = parseDigits(text)?.takeIf { it > 0 }

    private fun parsePage(text: String): Long? = parseDigits(text)?.takeIf { it <= Int.MAX_VALUE }

    private fun parseDigits(text: String): Long? =
        if (text.all { it in '0'..'9' }) text.toLongOrNull() else null
}
