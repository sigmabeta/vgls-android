package com.vgleadsheets.composables.previews.screens

import net.sigmabeta.sage.testing.screenshot.ScreenshotTest
import org.junit.Test

class BrowseScreenshots : ScreenshotTest() {
    @Test
    fun browseScreen() {
        snapshot {
            BrowseScreen(syntheticWidthClass = widthClass)
        }
    }

    @Test
    fun browseScreenLoading() {
        snapshot {
            BrowseScreenLoading(syntheticWidthClass = widthClass)
        }
    }
}
