package com.vgleadsheets.composables.previews.screens

import net.sigmabeta.sage.testing.screenshot.ScreenshotTest
import org.junit.Test

class MenuScreenshots : ScreenshotTest() {
    @Test
    fun menuScreen() {
        snapshot {
            MenuScreen(syntheticWidthClass = widthClass)
        }
    }

    @Test
    fun menuScreenLoading() {
        snapshot {
            MenuScreenLoading(syntheticWidthClass = widthClass)
        }
    }
}
