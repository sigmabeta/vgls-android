package com.vgleadsheets.composables.subs

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import coil3.ColorImage
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.decode.DataSource
import coil3.intercept.Interceptor
import coil3.request.ImageResult
import coil3.request.SuccessResult
import com.vgleadsheets.images.LoadingIndicatorConfig
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.awaitCancellation
import net.sigmabeta.sage.images.PdfSize
import net.sigmabeta.sage.pdf.PdfConfigById
import net.sigmabeta.sage.ui.SageStringId
import net.sigmabeta.sage.ui.StringProvider
import net.sigmabeta.sage.ui.composables.LocalSageStringProvider
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A Sheet's content description belongs to the container, so the viewer and the benchmark can name a
 * Page before anything has rendered. Each state must still expose the label exactly once, over the
 * Sheet's own bounds, never over the Page image alone.
 */
@OptIn(ExperimentalTestApi::class, DelicateCoilApi::class)
class CrossfadeSheetLabelTest {
    @Test
    fun `a sheet still loading carries the label once, over the placeholder`() = runComposeUiTest {
        renderSheet(NeverLoads)

        assertOneLabelOverTheSheet()
        // Nothing has rendered yet: the paper fill behind an empty placeholder.
        assertEquals(PAPER, centrePixel())
    }

    @Test
    fun `a sheet that failed to load carries the label once, over its error state`() = runComposeUiTest {
        renderSheet(Fails)

        waitUntil(timeoutMillis = FIVE_SECONDS) {
            onAllNodesWithText(FIXED_TEXT).fetchSemanticsNodes().isNotEmpty()
        }
        assertOneLabelOverTheSheet()
    }

    @Test
    fun `a rendered sheet carries the label once, over the page`() = runComposeUiTest {
        renderSheet(Succeeds)

        waitUntil(timeoutMillis = FIVE_SECONDS) { centrePixel().isPageColour() }
        assertOneLabelOverTheSheet()
        assertEquals(PAGE_COLOUR, centrePixel())
    }

    private fun ComposeUiTest.renderSheet(interceptor: Interceptor) {
        SingletonImageLoader.setUnsafe(
            object : SingletonImageLoader.Factory {
                override fun newImageLoader(context: PlatformContext): ImageLoader =
                    ImageLoader.Builder(context)
                        .components { add(interceptor) }
                        .build()
            },
        )

        setContent {
            CompositionLocalProvider(LocalSageStringProvider provides FixedStrings) {
                Box(Modifier.size(SHEET_WIDTH.dp, SHEET_HEIGHT.dp).testTag(SHEET_TAG)) {
                    CrossfadeSheet(
                        pdfConfigById = PdfConfigById(
                            documentId = 1,
                            pageNumber = 0,
                            isAltSelected = false,
                            pdfSize = PdfSize.FILL,
                        ),
                        contentDescription = DESCRIPTION,
                        loadingIndicatorConfig = LoadingIndicatorConfig(
                            title = "Some Song",
                            gameName = "Some Game",
                            composers = listOf("A Composer").toImmutableList(),
                            pageNumber = 0,
                            loaderSize = PdfSize.FILL,
                        ),
                        sheetId = 1,
                        showDebug = false,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }

    private fun ComposeUiTest.assertOneLabelOverTheSheet() {
        onAllNodesWithContentDescription(DESCRIPTION).assertCountEquals(1)

        // The label must stay over the Sheet's own box, not shrink to whatever has rendered inside it.
        val label = onNodeWithContentDescription(DESCRIPTION).fetchSemanticsNode()
        val sheet = onNodeWithTag(SHEET_TAG).fetchSemanticsNode()
        assertEquals(sheet.size, label.size)
    }

    private fun ComposeUiTest.centrePixel(): Color {
        val pixels = onNodeWithTag(SHEET_TAG).captureToImage().toPixelMap()
        return pixels[pixels.width / 2, pixels.height / 2]
    }

    private fun Color.isPageColour() =
        red < COLOUR_TOLERANCE && green < COLOUR_TOLERANCE && blue > 1f - COLOUR_TOLERANCE

    /** Every string resolves to one recognisable value, so the error state's text is assertable. */
    private object FixedStrings : StringProvider {
        override fun getString(string: SageStringId) = FIXED_TEXT
        override fun getStringOneArg(string: SageStringId, arg: String) = FIXED_TEXT
        override fun getStringOneInt(string: SageStringId, arg: Int) = FIXED_TEXT
        override fun getStringTwoArgs(string: SageStringId, first: String, second: String) = FIXED_TEXT
    }

    /** The Page's own render, so "did the bitmap arrive" is a pixel rather than a wait for a guess. */
    private object Succeeds : Interceptor {
        override suspend fun intercept(chain: Interceptor.Chain): ImageResult = SuccessResult(
            image = ColorImage(PAGE_COLOUR_ARGB),
            request = chain.request,
            dataSource = DataSource.MEMORY,
        )
    }

    private object Fails : Interceptor {
        override suspend fun intercept(chain: Interceptor.Chain): ImageResult =
            throw IllegalStateException("The Page could not be rendered")
    }

    /** Suspends for good: the Sheet stays in its loading state for the length of the test. */
    private object NeverLoads : Interceptor {
        override suspend fun intercept(chain: Interceptor.Chain): ImageResult = awaitCancellation()
    }

    private companion object {
        const val DESCRIPTION = "Some Song from Some Game, page 1"
        const val SHEET_TAG = "sheet"
        const val FIXED_TEXT = "a fixed string"
        const val SHEET_WIDTH = 200f
        const val SHEET_HEIGHT = 300f
        const val COLOUR_TOLERANCE = 0.02f
        const val FIVE_SECONDS = 5_000L

        /** Opaque blue: unlike the page's paper, and unlike the error state's half-black overlay. */
        val PAGE_COLOUR_ARGB = 0xFF0000FF.toInt()
        val PAGE_COLOUR = Color.Blue
        val PAPER = Color.White
    }
}
