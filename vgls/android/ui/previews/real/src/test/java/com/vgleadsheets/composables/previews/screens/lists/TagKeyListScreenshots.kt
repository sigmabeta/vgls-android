package com.vgleadsheets.composables.previews.screens.lists

import net.sigmabeta.sage.testing.screenshot.ScreenshotTest
import org.junit.Test

class TagKeyListScreenshots : ScreenshotTest() {
    @Test
    fun tagKeyListScreen() {
        snapshot {
            TagKeyList(syntheticWidthClass = widthClass)
        }
    }

    @Test
    fun tagKeyListScreenLoading() {
        snapshot {
            TagKeyListLoading(syntheticWidthClass = widthClass)
        }
    }
}
