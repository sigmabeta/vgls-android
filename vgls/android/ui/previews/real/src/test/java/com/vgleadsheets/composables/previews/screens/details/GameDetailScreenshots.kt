package com.vgleadsheets.composables.previews.screens.details

import net.sigmabeta.sage.testing.screenshot.ScreenshotTest
import org.junit.Test

class GameDetailScreenshots : ScreenshotTest() {
    @Test
    fun gameDetailScreen() {
        snapshot {
            GameDetail(syntheticWidthClass = widthClass)
        }
    }

    @Test
    fun gameDetailScreenLoading() {
        snapshot {
            GameDetailLoading(syntheticWidthClass = widthClass)
        }
    }
}
