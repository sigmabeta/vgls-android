package com.vgleadsheets.uitest

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import coil3.SingletonImageLoader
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
@OptIn(ExperimentalTestApi::class)
class VglsUiTest internal constructor(
    compose: ComposeUiTest,
    private val graph: TestAppGraph,
) : SageUiTest(compose) {
    init {
        // The shell's images resolve through Coil's singleton, as in both apps.
        SingletonImageLoader.setUnsafe(graph.imageLoader)
    }

    override val hatchet: Hatchet get() = graph.hatchet

    override val viewModelFactory: MetroViewModelFactory get() = graph.metroViewModelFactory

    /** The shell both apps host: the renderers over the app's strings, then the remastered UI. */
    @Composable
    override fun Content() {
        ProvideVglsRenderers(graph.stringProvider) {
            RemasterAppUi(modifier = Modifier.fillMaxSize())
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

    private companion object {
        /** The harness's own load timeout (`waitForContent`). */
        const val LOAD_TIMEOUT_MS = 10_000L
    }
}
