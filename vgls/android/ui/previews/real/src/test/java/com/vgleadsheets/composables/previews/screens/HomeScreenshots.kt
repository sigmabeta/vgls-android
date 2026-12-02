package com.vgleadsheets.composables.previews.screens

import net.sigmabeta.sage.testing.screenshot.ScreenshotTest
import org.junit.Test

class HomeScreenshots : ScreenshotTest() {
    @Test
    fun homeScreen() {
        snapshot {
            HomeScreen(syntheticWidthClass = widthClass)
        }
    }

    @Test
    fun homeScreenLoading() {
        snapshot {
            HomeScreenLoading(syntheticWidthClass = widthClass)
        }
    }
}
