package com.vgleadsheets.composables.previews.screens.lists

import net.sigmabeta.sage.testing.screenshot.ScreenshotTest
import org.junit.Test

class GameListScreenshots : ScreenshotTest() {
    @Test
    fun gameListScreen() {
        snapshot {
            GameList(syntheticWidthClass = widthClass)
        }
    }

    @Test
    fun gameListScreenLoading() {
        snapshot {
            GameListLoading(syntheticWidthClass = widthClass)
        }
    }
}
