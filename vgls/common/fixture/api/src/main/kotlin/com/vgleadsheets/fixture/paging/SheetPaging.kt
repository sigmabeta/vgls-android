package com.vgleadsheets.fixture.paging

import com.vgleadsheets.fixture.FixtureCatalog
import com.vgleadsheets.fixture.FixtureSong
import java.util.regex.Pattern

/**
 * The lowest-id song with exactly [pageCount] pages. The Fixture is generated from a fixed seed, so
 * this is the same song on every run; fails if the Fixture has none, since a paging Scenario on a
 * shorter song would measure a different workload.
 */
fun FixtureCatalog.firstSongWithPageCount(pageCount: Int): FixtureSong =
    songs.filter { it.pageCount == pageCount }.minByOrNull { it.id }
        ?: error("The Fixture has no song with $pageCount pages")

/**
 * What the viewer calls a sheet's first page: `<title> from <game>, page 1` (the content description
 * its pager pages carry, which is the only text the viewer exposes once its controls have hidden).
 */
fun firstPageDescription(): Pattern = Pattern.compile(".+, page 1")

/**
 * Decides when the viewer's on-screen controls can be taken as hidden. They hide in two steps after
 * the screen opens: the system bars after about 1.5 s, then the page buttons 1 s after that (plus a
 * short fade). Nothing in the viewer's accessibility tree says so directly, so this reads the system
 * bars' presence: the controls count as hidden once the bars have been gone for [barsGoneMs].
 *
 * If the bars never read as hidden (a device that keeps a system window in the tree), it falls back to
 * elapsed time: [patienceMs] after the first reading of a wait, which is longer than both steps.
 *
 * One instance serves every iteration: a gap of more than [pollGapMs] between readings means a new
 * wait (the next iteration), so nothing carries over.
 */
class ViewerControlsGate(
    private val barsGoneMs: Long = BARS_GONE_MS,
    private val patienceMs: Long = PATIENCE_MS,
    private val pollGapMs: Long = POLL_GAP_MS,
) {
    private var waitStartMs: Long? = null
    private var lastReadingMs: Long = 0
    private var hiddenSinceMs: Long? = null

    /** @return true once the controls can be taken as hidden. */
    fun observe(nowMs: Long, barsHidden: Boolean): Boolean {
        val start = waitStartMs
        if (start == null || nowMs - lastReadingMs > pollGapMs) {
            waitStartMs = nowMs
            hiddenSinceMs = null
        }
        lastReadingMs = nowMs
        hiddenSinceMs = if (barsHidden) hiddenSinceMs ?: nowMs else null

        val hiddenSince = hiddenSinceMs
        val barsLongGone = hiddenSince != null && nowMs - hiddenSince >= barsGoneMs
        return barsLongGone || nowMs - checkNotNull(waitStartMs) >= patienceMs
    }

    companion object {
        /** The buttons' 1 s timer starts when the bars hide; the rest covers their fade-out. */
        const val BARS_GONE_MS = 1_500L

        /** The bars hide after 1.5 s and the buttons 1 s later, plus fades, with slack. */
        const val PATIENCE_MS = 4_000L

        /** Slightly above the library's 200 ms poll, well below a wait of one iteration to the next. */
        const val POLL_GAP_MS = 1_000L
    }
}

private val PAGE_LABEL = Regex(", page (\\d+)@-?\\d+,-?\\d+$")

/**
 * Whether a pager's position fingerprint (`<description>@<left>,<top>` entries) lists sheet page
 * [page], 1-based. A paging stroke that snapped back would leave the old page showing, so this is what
 * tells a stroke that turned the page from one that did not.
 */
fun List<String>.showsSheetPage(page: Int): Boolean =
    any { entry -> PAGE_LABEL.find(entry)?.groupValues?.get(1)?.toIntOrNull() == page }
