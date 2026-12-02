package com.vgleadsheets.composables.previews.screens.lists

import net.sigmabeta.sage.testing.screenshot.ScreenshotTest
import org.junit.Test

class TagValueListScreenshots : ScreenshotTest() {
    @Test
    fun tagValueListScreen() {
        snapshot {
            TagValueList(syntheticWidthClass = widthClass)
        }
    }

    @Test
    fun tagValueListScreenLoading() {
        snapshot {
            TagValueListLoading(syntheticWidthClass = widthClass)
        }
    }
}
