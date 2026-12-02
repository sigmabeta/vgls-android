package com.vgleadsheets.composables.previews.screens.lists

import net.sigmabeta.sage.testing.screenshot.ScreenshotTest
import org.junit.Test

class ComposerListScreenshots : ScreenshotTest() {
    @Test
    fun composerListScreen() {
        snapshot {
            ComposerList(syntheticWidthClass = widthClass)
        }
    }

    @Test
    fun composerListScreenLoading() {
        snapshot {
            ComposerListLoading(syntheticWidthClass = widthClass)
        }
    }
}
