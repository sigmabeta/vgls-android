package com.vgleadsheets.composables.previews.screens

import com.android.resources.ScreenOrientation
import net.sigmabeta.sage.testing.screenshot.ScreenshotDevices
import net.sigmabeta.sage.testing.screenshot.ScreenshotDevices.variant
import net.sigmabeta.sage.testing.screenshot.ScreenshotTest
import org.junit.Test
import org.junit.runners.Parameterized

class ViewerScreenshots : ScreenshotTest() {
    @Test
    fun viewerScreen() {
        snapshot {
            Viewer(syntheticWidthClass = widthClass)
        }
    }

    @Test
    fun viewerScreenLoading() {
        snapshot {
            ViewerLoading(syntheticWidthClass = widthClass)
        }
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = ScreenshotDevices.SUFFIX_TESTNAME)
        fun devices(): Iterable<Array<Any>> {
            val matrix = ScreenshotDevices.matrix
            return matrix.variant("(Landscape)") { it.copy(orientation = ScreenOrientation.LANDSCAPE) } +
                matrix.variant("(Portrait)") { it.copy(orientation = ScreenOrientation.PORTRAIT) }
        }
    }
}
