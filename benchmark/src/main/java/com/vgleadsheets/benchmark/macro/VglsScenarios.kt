package com.vgleadsheets.benchmark.macro

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import com.vgleadsheets.fixture.FixtureConstants
import com.vgleadsheets.fixture.FixtureGenerator
import com.vgleadsheets.fixture.ScrollTargets
import com.vgleadsheets.fixture.hash
import com.vgleadsheets.fixture.paging.ViewerControlsGate
import com.vgleadsheets.fixture.paging.firstPageDescription
import com.vgleadsheets.fixture.paging.firstSongWithPageCount
import com.vgleadsheets.fixture.paging.showsSheetPage
import com.vgleadsheets.fixture.restore.BenchmarkBroadcast
import com.vgleadsheets.fixture.restore.FixtureHashRecorder
import com.vgleadsheets.nav.DeepLink
import com.vgleadsheets.nav.Destination
import com.vgleadsheets.trace.TraceSections
import java.util.regex.Pattern
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import net.sigmabeta.sage.perfbench.device.BenchApp
import net.sigmabeta.sage.perfbench.device.Gestures
import net.sigmabeta.sage.perfbench.device.Ready
import net.sigmabeta.sage.perfbench.device.ScrollerKind
import net.sigmabeta.sage.perfbench.device.Seed
import net.sigmabeta.sage.perfbench.device.ScrollerFinder
import net.sigmabeta.sage.perfbench.device.SettleState
import net.sigmabeta.sage.perfbench.device.SettleTracker
import net.sigmabeta.sage.perfbench.device.StartupKind
import net.sigmabeta.sage.perfbench.device.StartupSpec
import net.sigmabeta.sage.perfbench.device.StartPoint
import net.sigmabeta.sage.perfbench.device.Stroke
import net.sigmabeta.sage.perfbench.device.StrokeDirection
import net.sigmabeta.sage.perfbench.device.UiSpec
import net.sigmabeta.sage.perfbench.device.launchChecked

/**
 * What is specific to VGLeadSheets: the app under test, its Scenario ids and each Scenario's recipe.
 * Launching, settling, strokes, position checks, measuring and writing the result are SAGE's
 * perfbench-device.
 *
 * The app is the minified `benchmark` build (`com.vgleadsheets.benchmark`), which opens on the
 * generated Fixture and has no network. Everything a Scenario needs from it goes through the two
 * broadcast receivers documented in `docs/benchmark-app.md`:
 *
 * - **Restore** (once per Scenario, in the seed): puts the Fixture databases in place. The result's
 *   Fixture hash is the one the app reports here, not one computed by the test.
 * - **Reset** (before every iteration): puts user content back and clears Coil's memory cache in the
 *   running process, so each iteration starts from the same state with a warm process.
 */
internal object VglsScenarios {
    const val TARGET_PACKAGE = "com.vgleadsheets.benchmark"

    private const val RESTORE_RECEIVER = "$TARGET_PACKAGE/com.vgleadsheets.benchmark.BenchmarkRestoreReceiver"
    private const val RESET_RECEIVER = "$TARGET_PACKAGE/com.vgleadsheets.benchmark.BenchmarkResetReceiver"

    /**
     * `Intent.FLAG_INCLUDE_STOPPED_PACKAGES`: a freshly installed app is in the stopped state and
     * would not get the broadcast.
     */
    private const val INCLUDE_STOPPED_PACKAGES = 32

    /**
     * Home's section titles (the app's `home_section_*` strings). A title shows while its content is
     * still loading, so it proves Home composed, not that its modules finished; the settle wait that
     * follows is what waits for sections to land (see [homeScroll]).
     */
    private val HOME_SECTION_TITLES = Pattern.compile(
        "Jump Back In|Songs You're Stuck On|Frequently Played (Games|Composers|Tags)|" +
            "Popular Games|Prolific Composers|Try These Songs|RNG Take the Wheel",
    )

    /**
     * Content that exists only once Home has an image-bearing row: a sheet ("<title> from <game>, page N",
     * from `SheetPageItem`, which Home's sheet cards wrap; the Fixture's first Home row is sheets) or a game's
     * cover, whose accessibility description is the game's name (every Fixture game name ends in one of the
     * same suffixes). A section
     * title is not content (it shows while the section loads), and neither is a skeleton row. This only holds
     * the trace open so the report lands inside the measured window; the time itself is the app's own report.
     */
    private val HOME_CONTENT: BySelector = By.desc(
        Pattern.compile(
            "(.* (${FixtureConstants.GAME_NAME_SUFFIXES.joinToString("|")}))|(.+ from .+, page \\d+)",
        ),
    )

    private const val CONTENT_TIMEOUT_MS = 20_000L

    /**
     * Strokes toward the end per Home cycle: Home is several screens tall, so one stroke never leaves
     * the first one. Check on a device that the image and sheet sections come out non-zero.
     */
    private const val HOME_PAGES = 2

    /** Browse lists are many screens tall; two strokes out is the same reach as Home's. */
    private const val LIST_PAGES = 2

    private val GAMES_TITLE = Pattern.compile("Browse by Game")
    private val SONGS_TITLE = Pattern.compile("Browse All Sheets")
    private val COMPOSERS_TITLE = Pattern.compile("Browse by Composer")

    /**
     * Game detail's section headers. They are only emitted once their section's data has loaded, so
     * (unlike a title) they prove the screen's own content landed, and no Home or Browse row carries them.
     */
    private val GAME_DETAIL_HEADERS = Pattern.compile("Composers on VGLS|Sheets on VGLS")

    // Image sections: SAGE's GridImage/CrossfadeImage; sheet sections: the app's own.
    private val IMAGE_SECTIONS = listOf("GridImage", "CrossfadeImage")
    private val SHEET_SECTIONS = listOf(
        TraceSections.PDF_THUMBNAIL,
        TraceSections.CROSSFADE_SHEET,
        TraceSections.PDF_RENDER_PAGE,
    )

    /**
     * What every list Scenario asks for, so each result carries the image, sheet-thumbnail and PDF sections
     * (a section the screen never composes is simply left out of its result).
     */
    private val ALL_SECTIONS = IMAGE_SECTIONS + SHEET_SECTIONS

    /** The Fixture game with the most songs, so its detail screen is long enough to scroll. */
    private val gameDetailId: Long by lazy { ScrollTargets.gameWithMostSongs(FixtureGenerator.generate()) }

    private val fixture = FixtureHashRecorder()

    val app = BenchApp(
        targetPackage = TARGET_PACKAGE,
        launcherActivity = "com.vgleadsheets.remaster.RemasteredActivity",
        deepLinkScheme = DeepLink.SCHEME,
        fixtureHash = { fixture.hash() },
        provenance = {
            buildJsonObject {
                put("build", "benchmark")
                put("fixtureReady", fixture.ready().data)
            }
        },
    )

    /**
     * Home first, then the four browse Scenarios, then sheet paging; the order is the order in the result file.
     * Lazy: the recipes read properties declared further down, which are not initialised yet here.
     */
    val uiScenarios: List<UiSpec> by lazy {
        listOf(homeScroll(), gamesScroll(), songsScroll(), composersScroll(), gameDetailScroll(), sheetPaging())
    }

    val startupScenarios: List<StartupSpec> by lazy {
        listOf(
            startup(id = "startup.cold", testName = "coldStartup", kind = StartupKind.COLD),
            startup(id = "startup.warm", testName = "warmStartup", kind = StartupKind.WARM),
        )
    }

    /** Every Scenario id, so a test class can tell another class's id from a typo. */
    val allIds: List<String> by lazy { uiScenarios.map { it.id } + startupScenarios.map { it.id } }

    private fun homeScroll(): UiSpec = uiSpec(
        id = "ui.home_scroll",
        testName = "homeScroll",
        start = StartPoint.DeepLink(Destination.HOME.noArgs()),
        ready = Ready(landing = By.text(HOME_SECTION_TITLES)),
        // Image sections come from SAGE's GridImage/CrossfadeImage; the sheet sections are the app's own.
        traceSections = ALL_SECTIONS,
        gesture = { cycles -> cycle(ScrollerKind.VERTICAL, cycles, "Home", pages = HOME_PAGES) },
    )

    /*
     * The four Scenarios below are opened by a Deep link to a pushed screen. The launch clears the task
     * and puts Home beneath it, so Home's loads run during the landing too; they have settled (and the
     * seed's pass has warmed them) by the time the settle wait on the pushed screen's list returns,
     * but a late Home emission could still land inside a measured frame. Home is covered, so it draws
     * nothing, yet its image requests are not traced as this screen's sections.
     */

    private fun gamesScroll(): UiSpec =
        listScroll("games_scroll", "gamesScroll", "Games", Destination.GAMES_LIST.noArgs(), GAMES_TITLE)

    private fun songsScroll(): UiSpec =
        listScroll("songs_scroll", "songsScroll", "Songs", Destination.SONGS_LIST.noArgs(), SONGS_TITLE)

    private fun composersScroll(): UiSpec = listScroll(
        "composers_scroll",
        "composersScroll",
        "Composers",
        Destination.COMPOSERS_LIST.noArgs(),
        COMPOSERS_TITLE,
    )

    // The game is computed from the generator rather than copied, and checked by a host test (ScrollTargetsTest).
    private fun gameDetailScroll(): UiSpec = listScroll(
        "game_detail_scroll",
        "gameDetailScroll",
        "Game detail",
        Destination.GAME_DETAIL.forId(gameDetailId),
        GAME_DETAIL_HEADERS,
    )

    /** A screen that is one tall vertical list, opened by a Deep link and scrolled [LIST_PAGES] strokes and back. */
    private fun listScroll(idSuffix: String, testName: String, label: String, route: String, landing: Pattern): UiSpec =
        uiSpec(
            id = "ui.$idSuffix",
            testName = testName,
            start = StartPoint.DeepLink(route),
            ready = Ready(landing = By.text(landing)),
            traceSections = ALL_SECTIONS,
            gesture = { cycles -> cycle(ScrollerKind.VERTICAL, cycles, label, pages = LIST_PAGES) },
        )

    /**
     * The viewer's six-page (maximum) song: the lowest-id one in the Fixture. The app is the one that
     * restores the Fixture; this only needs to name the same song, which the seed checks by hash.
     */
    private val fixtureCatalog by lazy { FixtureGenerator.generate() }
    private val pagedSong by lazy { fixtureCatalog.firstSongWithPageCount(FixtureConstants.MAX_PAGE_COUNT) }

    /**
     * Paging strokes per direction in a cycle: all the way to the last page and back, so every page's
     * render lands inside the measured window (the first two come from the viewer's own prefetch
     * and are the only ones the unmeasured seed pass leaves cached).
     */
    private val pagingStrokes = FixtureConstants.MAX_PAGE_COUNT - 1

    /**
     * One stroke's length as a share of the strip's gesture area (its width minus the gesture margins
     * on both sides, 80% of the screen): 0.75 is 60% of the screen, and in portrait, where a Page is
     * the screen's width, 60% of a Page minus touch slop. The stroke is a no-fling drag, so the strip
     * decides on distance alone: it Turns once the drag passes half a Page, and one drag moves at most
     * one Page, so overshooting half a Page is safe. Re-check it on a device.
     */
    private const val PAGING_STROKE_PERCENT = 0.75f

    private val pagingControlsGate = ViewerControlsGate()

    /**
     * The viewer is SAGE's full-screen page strip, announced as a horizontal scroller, which SAGE's
     * default scroller finder would take for a list when it is taller than wide; it is the only
     * scrollable on screen, so the biggest one is it.
     */
    private val stripFinder = ScrollerFinder { device, _ ->
        device.findObjects(By.scrollable(true))
            .mapNotNull { node -> runCatching { node.visibleBounds }.getOrNull()?.let { node to it } }
            .maxByOrNull { (_, bounds) -> bounds.width() * bounds.height() }
            ?.first
            ?: error("The viewer exposed no scrollable page strip")
    }

    private fun sheetPaging(): UiSpec = uiSpec(
        id = "ui.sheet_paging",
        testName = "sheetPaging",
        start = StartPoint.DeepLink(Destination.SONG_VIEWER.forTwoArgs(pagedSong.id, 0)),
        // Each page's image carries "<title> from <game>, page N", the one text the viewer shows once
        // its controls have hidden; it is also what the position check reads.
        ready = Ready(
            landing = By.desc(firstPageDescription()),
            // The chrome and then the page buttons hide on timers after the screen opens; measuring
            // before that would include their fades.
            until = { device ->
                val barsHidden = !device.hasObject(By.pkg(SYSTEM_UI_PACKAGE))
                pagingControlsGate.observe(System.nanoTime() / NANOS_PER_MILLI, barsHidden)
            },
        ),
        // The viewer draws each tile through SAGE's region decoder, so a region decode is the only PDF
        // section it emits. The seed's unmeasured pass pages through every page and back (see seed), then
        // reset clears the in-memory caches, so each iteration renders again. The 10 s play record is
        // undone by reset.
        traceSections = listOf(TraceSections.PDF_RENDER_REGION),
        gesture = { cycles -> pageThroughSong(cycles) },
        // The first page slides into place after it appears (the bars hide, the image lands), so its position
        // must hold still before it becomes the start every cycle is checked against.
        settleOn = ScrollerKind.HORIZONTAL,
        scrollerFinder = stripFinder,
    )

    /** Turns every page of the song and back, [cycles] times, failing unless each stroke turned exactly one page. */
    private fun Gestures.pageThroughSong(cycles: Int) {
        val start = position(ScrollerKind.HORIZONTAL)
        check(start.showsSheetPage(1)) { "The viewer did not start on page 1: $start" }
        repeat(cycles) { cycle ->
            for (direction in listOf(StrokeDirection.RIGHT, StrokeDirection.LEFT)) {
                repeat(pagingStrokes) { step ->
                    stroke(ScrollerKind.HORIZONTAL, Stroke(direction, PAGING_STROKE_PERCENT))
                    val expected = if (direction == StrokeDirection.RIGHT) step + 2 else pagingStrokes - step
                    val now = position(ScrollerKind.HORIZONTAL)
                    check(now.showsSheetPage(expected)) {
                        "Stroke ${step + 1} $direction of cycle ${cycle + 1} did not land on page $expected: $now"
                    }
                }
            }
            checkReturned(ScrollerKind.HORIZONTAL, "The viewer", start, "after cycle ${cycle + 1} of $cycles")
        }
    }

    /**
     * A launch measured up to Time to first content: the benchmark build reports the Activity fully drawn when
     * Home composes its first image-bearing row, loaded or not, and `StartupTimingMetric` records that as
     * `timeToFullDisplayMs`. The launcher intent is used because the launch is what is measured.
     *
     * - **Seed** (once, after the compilation reset, unmeasured): restore, force-stop, then one launch to Home's
     *   content, so the databases, the images and the sheets Home shows exist as files and the app has run once.
     *   For [StartupKind.COLD] the library then kills the process and drops the page cache itself.
     * - **beforeEach**: none for COLD, because COLD kills the process before the setup block runs and a reset
     *   broadcast would start it again, making the launch not cold. Startup launches write no user content, so
     *   nothing needs resetting. WARM keeps the process, so Coil's memory cache would otherwise carry Home's
     *   images from one iteration into the next; the reset clears it and finishes the old Activity, so every
     *   iteration launches a new Activity into the same memory state.
     */
    private fun startup(id: String, testName: String, kind: StartupKind) = StartupSpec(
        id = id,
        testName = testName,
        kind = kind,
        awaitContent = HOME_CONTENT,
        awaitContentTimeoutMs = CONTENT_TIMEOUT_MS,
        seed = Seed { scope -> seedStartup(scope) },
        beforeEach = if (kind == StartupKind.WARM) ::resetWarmProcess else null,
    )

    private fun resetWarmProcess(scope: MacrobenchmarkScope) = reset(scope.device)

    private fun seedStartup(scope: MacrobenchmarkScope) {
        val device = scope.device
        restore(device)
        device.executeShellCommand("am force-stop $TARGET_PACKAGE")
        scope.launchChecked(app, StartPoint.Launcher)
        check(device.wait(Until.hasObject(HOME_CONTENT), CONTENT_TIMEOUT_MS)) {
            "The seed launch never showed Home's content (focused package ${device.currentPackageName})"
        }
        device.waitForIdle()
    }

    /**
     * A `ui` Scenario with the app's seed and reset protocol attached. The seed needs the Scenario's own
     * start, ready signal and gesture (its unmeasured pass), which is why it is built here.
     */
    private fun uiSpec(
        id: String,
        testName: String,
        start: StartPoint,
        ready: Ready,
        traceSections: List<String>,
        gesture: Gestures.(cycles: Int) -> Unit,
        settleOn: ScrollerKind? = ScrollerKind.VERTICAL,
        scrollerFinder: ScrollerFinder = ScrollerFinder.Default,
    ) = UiSpec(
        id = id,
        testName = testName,
        start = start,
        ready = ready,
        traceSections = traceSections,
        gesture = gesture,
        seed = Seed { scope -> seed(scope, start, ready, gesture, scrollerFinder, settleOn) },
        settleOn = settleOn,
        scrollerFinder = scrollerFinder,
        beforeEach = { scope -> reset(scope.device) },
        // The spec: its files are on disk before measuring (the seed's pass), not loaded by a warm-up
        // cycle inside every iteration.
        warmUpCycles = 0,
    )

    /**
     * Runs once per Scenario, after the compilation reset (which reinstalls the app) and unmeasured:
     *
     * 1. restore the Fixture and require its ready signal;
     * 2. force-stop, because a database must not be replaced under a live process;
     * 3. one unmeasured pass of the Scenario, so the images and sheets it shows are on disk
     *    (downloaded from the Fixture, rendered and cached) before the first measured iteration.
     *
     * The app is left running; the reset that precedes every iteration then returns it to the known state.
     */
    private fun seed(
        scope: MacrobenchmarkScope,
        start: StartPoint,
        ready: Ready,
        gesture: Gestures.(cycles: Int) -> Unit,
        finder: ScrollerFinder,
        settleOn: ScrollerKind?,
    ) {
        val device = scope.device
        confirmImmersiveMode(device)
        restore(device)
        device.executeShellCommand("am force-stop $TARGET_PACKAGE")

        scope.launchChecked(app, start)
        check(device.wait(Until.hasObject(ready.landing), ready.timeoutMs)) {
            "The seed pass never reached its first screen (focused package ${device.currentPackageName})"
        }
        check(device.wait(Until.hasObject(By.scrollable(true)), ready.timeoutMs)) {
            "The seed pass's screen exposed no scrollable content"
        }
        val gestures = Gestures(scope, finder)
        settleOn?.let { awaitSettled(gestures, it) }
        gestures.gesture(SEED_CYCLES)
    }

    /**
     * Android shows a one-time "Viewing full screen" overlay the first time an app hides the system bars
     * (the viewer does); it covers the screen and takes UiAutomator's focus. Marking it as confirmed is
     * a device setting that outlives the run (the shell may write it; the key is the same before and
     * after API 30).
     */
    private fun confirmImmersiveMode(device: UiDevice) {
        device.executeShellCommand("settings put secure immersive_mode_confirmations confirmed")
    }

    private fun restore(device: UiDevice) {
        val output = device.executeShellCommand("am broadcast -f $INCLUDE_STOPPED_PACKAGES -n $RESTORE_RECEIVER")
        fixture.record(BenchmarkBroadcast.requireFixtureReady(output))
        // A Scenario that names a song by id needs the app's Fixture to be the one this test generates.
        check(fixture.hash() == fixtureCatalog.hash) {
            "The app restored Fixture ${fixture.hash()}, but this test's recipes are for ${fixtureCatalog.hash}"
        }
    }

    /** The reset broadcast: fails the Scenario unless the app answers `RESET_READY`. */
    private fun reset(device: UiDevice) {
        BenchmarkBroadcast.requireResetReady(device.executeShellCommand("am broadcast -n $RESET_RECEIVER"))
    }

    /** The library's settle rule, for a pass of ours that runs before the library's own wait does. */
    private fun awaitSettled(gestures: Gestures, kind: ScrollerKind) {
        val clockStart = System.nanoTime()
        val tracker = SettleTracker(startMs = 0)
        while (true) {
            val now = (System.nanoTime() - clockStart) / NANOS_PER_MILLI
            val reading = runCatching { gestures.position(kind) }.getOrNull()
            when (val state = tracker.observe(now, reading).state) {
                SettleState.Settled -> return
                SettleState.Waiting -> Thread.sleep(SettleTracker.SETTLE_POLL_MS)
                is SettleState.TimedOut -> error("The seed pass's screen never held still (last reading ${state.last})")
            }
        }
    }

    private const val SYSTEM_UI_PACKAGE = "com.android.systemui"
    private const val SEED_CYCLES = 1
    private const val NANOS_PER_MILLI = 1_000_000L
}
