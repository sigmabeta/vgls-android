package com.vgleadsheets.composables.previews.screens.lists

import net.sigmabeta.sage.testing.screenshot.ScreenshotTest
import org.junit.Test

class PartListScreenshots : ScreenshotTest() {
    @Test
    fun partListScreen() {
        snapshot {
            PartList(syntheticWidthClass = widthClass)
        }
    }
}
