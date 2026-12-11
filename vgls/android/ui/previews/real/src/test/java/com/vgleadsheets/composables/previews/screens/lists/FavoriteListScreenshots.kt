package com.vgleadsheets.composables.previews.screens.lists

import net.sigmabeta.sage.testing.screenshot.ScreenshotTest
import org.junit.Test

class FavoriteListScreenshots : ScreenshotTest() {
    @Test
    fun favoriteListScreen() {
        snapshot {
            FavoriteList(syntheticWidthClass = widthClass)
        }
    }

    @Test
    fun favoriteListScreenLoading() {
        snapshot {
            FavoriteListLoading(syntheticWidthClass = widthClass)
        }
    }
}
