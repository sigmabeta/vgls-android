package com.vgleadsheets.uitest

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import com.vgleadsheets.model.Part
import com.vgleadsheets.model.Song
import com.vgleadsheets.nav.Destination
import com.vgleadsheets.pdf.LocalSheetDecoderSource
import com.vgleadsheets.ui.viewer.ViewerTags
import com.vgleadsheets.ui.viewer.ViewerViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.math.abs
import net.sigmabeta.sage.appcomm.SageEvent
import net.sigmabeta.sage.viewmodel.factory.SageMetroViewModelFactory
import com.vgleadsheets.composables.ProvideVglsRenderers
import com.vgleadsheets.scaffold.RemasterAppUi
import com.vgleadsheets.uitest.harness.TestAppGraph
import com.vgleadsheets.uitest.harness.createTestAppGraph
import dev.zacsweers.metrox.viewmodel.MetroViewModelFactory
import kotlinx.coroutines.cancel
import net.sigmabeta.sage.components.IconNameListModel
import net.sigmabeta.sage.logging.Hatchet
import net.sigmabeta.sage.testing.uitest.SageUiTest
import net.sigmabeta.sage.testing.uitest.runSageUiTest

/**
 * Runs [block] against the real VGLS shell, hosted over a fresh [TestAppGraph], on the desktop JVM or
 * a device. When the test is over, the ViewModels are cleared and then the graph's app scope is
 * cancelled, so no catalogue sync or Home module work outlives its test.
 *
 * ```
 * runVglsUiTest {
 *     click("Browse")
 *     clickBrowseLink("By Composer")
 *     assertExistsWhenShown("Alona Franco")
 * }
 * ```
 */
@OptIn(ExperimentalTestApi::class)
fun runVglsUiTest(block: VglsUiTest.() -> Unit) {
    val graph = createTestAppGraph()
    try {
        runSageUiTest(create = { compose -> VglsUiTest(compose, graph) }, block = block)
    } finally {
        graph.coroutineScope.cancel()
    }
}

/**
 * The VGLS verbs over SAGE's [SageUiTest]. The catalogue arrives off the Compose clock (the fake API
 * syncs into the database on start), which `waitForIdle` does not wait for, so the verbs that act on
 * or assert loaded content wait for it to be shown first, for at most the harness's load timeout.
 */
@OptIn(ExperimentalTestApi::class, DelicateCoilApi::class)
class VglsUiTest internal constructor(
    compose: ComposeUiTest,
    private val graph: TestAppGraph,
) : SageUiTest(compose) {
    init {
        // The shell's images resolve through Coil's singleton, as in both apps.
        SingletonImageLoader.setUnsafe(graph.imageLoader)
    }

    override val hatchet: Hatchet get() = graph.hatchet

    /** The viewer's ViewModel, once the viewer has opened, so a spec can read its state. */
    private var viewerViewModel: ViewerViewModel? = null

    /** The graph's ViewModels, with the viewer's recorded as it is created. */
    override val viewModelFactory: MetroViewModelFactory = SageMetroViewModelFactory(
        viewModelProviders = graph.viewModelProviders,
        assistedFactoryProviders = graph.assistedFactoryProviders,
        manualAssistedFactoryProviders = graph.manualAssistedFactoryProviders + (
            ViewerViewModel.Factory::class to {
                val real = graph.manualAssistedFactoryProviders.getValue(ViewerViewModel.Factory::class)()
                    as ViewerViewModel.Factory
                ViewerViewModel.Factory { id, page -> real.create(id, page).also { viewerViewModel = it } }
            }
        ),
    )

    /**
     * The shell both apps host: the sheet decoder and the renderers over the app's strings, then the
     * remastered UI.
     */
    @Composable
    override fun Content() {
        CompositionLocalProvider(LocalSheetDecoderSource provides graph.sheetDecoderSource) {
            ProvideVglsRenderers(graph.stringProvider) {
                RemasterAppUi(modifier = Modifier.fillMaxSize())
            }
        }
    }

    /** Waits until a node shows [text], then clicks the only node showing it. */
    fun clickWhenShown(text: String) {
        waitForContent(text)
        click(text)
    }

    /**
     * Clicks Browse's link reading [name], once it is shown: the row, not a navigation tab with the
     * same label (Favorites is both).
     */
    fun clickBrowseLink(name: String) {
        waitForContent(name)
        clickItem<IconNameListModel>(name)
    }

    /** Clicks the only node announced as [description], once there is one. */
    fun clickContentDescription(description: String) {
        compose.waitUntil(timeoutMillis = LOAD_TIMEOUT_MS) {
            compose.onAllNodes(hasContentDescription(description)).fetchSemanticsNodes().isNotEmpty()
        }
        pauseForObservation()
        compose.onNodeWithContentDescription(description).performClick()
        compose.waitForIdle()
    }

    /** Waits until a node shows [text], then asserts that exactly one node shows it. */
    fun assertExistsWhenShown(text: String) {
        waitForContent(text)
        compose.onNodeWithText(text).assertExists()
    }

    /** Waits for the catalogue to hold a song matching [predicate], and returns the first one. */
    fun songWith(predicate: (Song) -> Boolean): Song {
        var found: Song? = null
        compose.waitUntil(timeoutMillis = LOAD_TIMEOUT_MS) {
            found = runBlocking { graph.songRepository.getAllSongs().first() }.firstOrNull(predicate)
            found != null
        }
        return checkNotNull(found)
    }

    /**
     * Rewrites [song] in the catalogue as having no lyric Pages (the fake catalogue has no such song),
     * and returns it as stored.
     */
    fun withoutLyrics(song: Song): Song {
        runBlocking {
            graph.songDataSource.remove(listOf(song.id))
            graph.songDataSource.insert(listOf(song.copy(lyricPageCount = 0, hasVocals = false)))
        }
        var stored: Song? = null
        compose.waitUntil(timeoutMillis = LOAD_TIMEOUT_MS) {
            stored = runBlocking { graph.songRepository.getSong(song.id).first() }.takeIf { it.lyricPageCount == 0 }
            stored != null
        }
        return checkNotNull(stored)
    }

    /**
     * Rewrites [song] in the catalogue as having [count] Pages for every part (the fake catalogue has
     * at most two), and returns it as stored.
     */
    fun withPages(song: Song, count: Int): Song {
        runBlocking {
            graph.songDataSource.remove(listOf(song.id))
            graph.songDataSource.insert(listOf(song.copy(pageCount = count, altPageCount = count)))
        }
        var stored: Song? = null
        compose.waitUntil(timeoutMillis = LOAD_TIMEOUT_MS) {
            stored = runBlocking { graph.songRepository.getSong(song.id).first() }.takeIf { it.pageCount == count }
            stored != null
        }
        return checkNotNull(stored)
    }

    /** Selects [part], as the Parts screen would, and waits until the app has taken it up. */
    fun selectPart(part: Part) {
        graph.selectedPartManager.setPart(part)
        compose.waitUntil(timeoutMillis = LOAD_TIMEOUT_MS) {
            graph.urlInfoProvider.urlInfoFlow.value.partId == part.apiId
        }
    }

    /**
     * Opens the viewer on [song]'s 0-based [page] by its route, as a Deep link does, and waits for the
     * Sheet to show [landsOn], which is [page] unless the link points past the Sheet.
     */
    fun openViewer(song: Song, page: Int, landsOn: Int = page) {
        navigateToViewer(song, page)
        val description = pageDescription(song, landsOn)
        compose.waitUntil(timeoutMillis = LOAD_TIMEOUT_MS) {
            compose.onAllNodes(hasContentDescription(description)).fetchSemanticsNodes().isNotEmpty()
        }
        // The viewer hides the app chrome a moment after it opens, which grows it to the whole window
        // and makes the strip place its Page again. A gesture sent while that happens is dropped, so
        // wait for the viewer to fill the window, and for the strip to stop placing itself, first.
        eventually("the viewer fills the window") { stripFillsRoot() }
        awaitStripAtRest()
        // The Page's node appears a frame before the strip is laid out: its Turn controls stay
        // disabled, and its scroll state unreadable, until telephoto reports the viewport. A gesture
        // sent in that window is swallowed, so wait for the strip to be armed first.
        assertPageFullyVisible(song, landsOn)
        eventually("the page strip is laid out and can scroll") {
            val range = compose.onAllNodes(stripMatcher()).fetchSemanticsNodes().singleOrNull()
                ?.config?.getOrNull(SemanticsProperties.HorizontalScrollAxisRange)
            range != null && range.maxValue.invoke() > 0f
        }
        compose.waitForIdle()
        pauseForObservation()
    }

    /** Makes the next [count] opens of a Sheet fail, as a download with no network would. */
    fun failNextSheetOpens(count: Int = 1) = graph.sheetDecoderSource.failNextOpens(count)

    /** Navigates to the viewer on [song]'s 0-based [page] by its route, without waiting for the Sheet. */
    fun navigateToViewer(song: Song, page: Int) {
        waitForContent(APP_NAME)
        compose.runOnUiThread {
            graph.eventDispatcher.sendEvent(
                SageEvent.NavigateTo(Destination.SONG_VIEWER.forTwoArgs(song.id, page.toLong()), source = "uitest"),
            )
        }
    }

    /** Presses [key] on the viewer's page strip. */
    fun pressViewerKey(key: ViewerKey) {
        strip().performKeyInput { pressKey(key.key) }
        compose.waitForIdle()
        pauseForObservation()
    }

    /** Taps one of the viewer's Turn buttons, with a pointer, as a user would. */
    fun clickViewerButton(button: ViewerButton) {
        compose.onNodeWithTag(button.tag).performTouchInput { click() }
        compose.waitForIdle()
        pauseForObservation()
    }

    /** Taps one of the viewer's Turn buttons twice, [QUICK_TAP_GAP_MS] apart: quicker than a double tap's limit. */
    fun doubleClickViewerButton(button: ViewerButton) {
        compose.onNodeWithTag(button.tag).performTouchInput {
            click()
            advanceEventTime(QUICK_TAP_GAP_MS)
            click()
        }
        compose.waitForIdle()
        pauseForObservation()
    }

    /**
     * Drags from the middle of one of the viewer's Turn buttons towards the screen's centre, slowly,
     * by [DRAG_PX]: across the previous button that scrolls back, across the next one forward.
     */
    fun dragAcrossViewerButton(button: ViewerButton) {
        val towardsCentre = if (button == ViewerButton.PREVIOUS) DRAG_PX else -DRAG_PX
        compose.onNodeWithTag(button.tag).performTouchInput {
            swipe(start = center, end = center + Offset(towardsCentre, 0f), durationMillis = DRAG_MS)
        }
        compose.waitForIdle()
        pauseForObservation()
    }

    /** Pinches the viewer's page strip open, zooming in. */
    fun zoomViewerIn() {
        strip().performTouchInput {
            pinch(
                start0 = center - Offset(PINCH_START_PX, 0f),
                end0 = center - Offset(PINCH_END_PX, 0f),
                start1 = center + Offset(PINCH_START_PX, 0f),
                end1 = center + Offset(PINCH_END_PX, 0f),
            )
        }
        compose.waitForIdle()
        pauseForObservation()
    }

    /** Asserts that [song]'s 0-based [page] comes to lie wholly inside the strip's viewport. */
    fun assertPageFullyVisible(song: Song, page: Int) = eventually("page ${page + 1} is fully visible") {
        isFullyVisible(song, page)
    }

    /** Asserts that [song]'s 0-based [page] is cut off by, or outside, the strip's viewport. */
    fun assertPageNotFullyVisible(song: Song, page: Int) =
        check(!isFullyVisible(song, page)) { "page ${page + 1} is fully visible" }

    /** Asserts that [button] is, or comes to be, enabled or disabled as [enabled] says. */
    fun assertViewerButtonEnabled(button: ViewerButton, enabled: Boolean) {
        eventually("${button.name} enabled = $enabled") {
            val node = compose.onAllNodesWithTag(button.tag).fetchSemanticsNodes().singleOrNull()
            node != null && (SemanticsProperties.Disabled !in node.config) == enabled
        }
        if (enabled) {
            compose.onNodeWithTag(button.tag).assertIsEnabled()
        } else {
            compose.onNodeWithTag(button.tag).assertIsNotEnabled()
        }
    }

    /** Asserts that the Turn buttons are, or come to be, shown or hidden as [shown] says. */
    fun assertViewerButtonsShown(shown: Boolean) = eventually("the Turn buttons shown = $shown") {
        ViewerButton.entries.all { compose.onAllNodesWithTag(it.tag).fetchSemanticsNodes().isNotEmpty() == shown }
    }

    /** Asserts that the viewer's state records [page] (0-based) as the Focused page, now or soon. */
    fun assertViewerFocusedPage(page: Int) = eventually("the viewer state's Focused page is $page") {
        viewerViewModel?.uiState?.value?.focusedPage == page
    }

    private fun stripMatcher() = SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange) and
        hasAnyDescendant(hasContentDescription(PAGE_DESCRIPTION_MARK, substring = true))

    private fun strip() = compose.onNode(stripMatcher())

    /** True when the strip fills the window, as it does once the viewer has hidden the app chrome. */
    private fun stripFillsRoot(): Boolean {
        fun Dp.matches(other: Dp) = abs((this - other).value) <= ROOT_SLACK_DP

        val root = compose.onRoot().getUnclippedBoundsInRoot()
        val strip = strip().getUnclippedBoundsInRoot()
        return strip.left.matches(root.left) &&
            strip.top.matches(root.top) &&
            strip.right.matches(root.right) &&
            strip.bottom.matches(root.bottom)
    }

    /** Waits until the strip's scroll position holds still, so it has finished placing its Page. */
    private fun awaitStripAtRest() {
        var previous: Float? = null
        var unchanged = 0
        compose.waitUntil(timeoutMillis = LOAD_TIMEOUT_MS) {
            val offset = stripRange()?.value?.invoke()
            unchanged = if (offset != null && offset == previous) unchanged + 1 else 0
            previous = offset
            unchanged >= AT_REST_SAMPLES
        }
    }

    private fun stripRange() = compose.onAllNodes(stripMatcher()).fetchSemanticsNodes().singleOrNull()
        ?.config?.getOrNull(SemanticsProperties.HorizontalScrollAxisRange)

    private fun isFullyVisible(song: Song, page: Int): Boolean {
        val nodes = compose.onAllNodes(hasContentDescription(pageDescription(song, page))).fetchSemanticsNodes()
        if (nodes.isEmpty()) return false
        val viewport = strip().getUnclippedBoundsInRoot()
        val bounds = compose.onNode(hasContentDescription(pageDescription(song, page))).getUnclippedBoundsInRoot()
        val slack = 1.dp
        return bounds.left >= viewport.left - slack && bounds.right <= viewport.right + slack
    }

    private fun eventually(what: String, condition: () -> Boolean) {
        try {
            compose.waitUntil(timeoutMillis = LOAD_TIMEOUT_MS) { condition() }
        } catch (timeout: ComposeTimeoutException) {
            throw AssertionError("Timed out waiting until $what", timeout)
        }
    }

    private fun pageDescription(song: Song, page: Int) =
        "${song.name} from ${song.gameName}$PAGE_DESCRIPTION_MARK${page + 1}"

    private companion object {
        /** The harness's own load timeout (`waitForContent`). */
        const val LOAD_TIMEOUT_MS = 10_000L

        /** The title Home shows once the shell is up. */
        const val APP_NAME = "VGLeadSheets"

        /** What every Page's description holds before its number. */
        const val PAGE_DESCRIPTION_MARK = ", page "

        const val QUICK_TAP_GAP_MS = 100L

        const val DRAG_PX = 500f
        const val DRAG_MS = 1_000L

        const val PINCH_START_PX = 20f
        const val PINCH_END_PX = 300f

        /** How far the strip's bounds may sit from the window's to count as filling it, in dp. */
        const val ROOT_SLACK_DP = 1f

        /** How many times the strip's offset must read the same to count as at rest. */
        const val AT_REST_SAMPLES = 3
    }
}

/** The keys that Turn the viewer. */
enum class ViewerKey(val key: Key) {
    LEFT(Key.DirectionLeft),
    RIGHT(Key.DirectionRight),
}

/** The viewer's Turn buttons. */
enum class ViewerButton(val tag: String) {
    PREVIOUS(ViewerTags.BUTTON_PREVIOUS),
    NEXT(ViewerTags.BUTTON_NEXT),
}
