package com.vgleadsheets.composables.previews.screens.lists

import net.sigmabeta.sage.testing.screenshot.ScreenshotTest
import org.junit.Test

class DifficultyValueListScreenshots : ScreenshotTest() {
    @Test
    fun difficultyValueListScreen() {
        snapshot {
            DifficultyValueList(syntheticWidthClass = widthClass)
        }
    }

    @Test
    fun difficultyValueListScreenLoading() {
        snapshot {
            DifficultyValueListLoading(syntheticWidthClass = widthClass)
        }
    }
}
