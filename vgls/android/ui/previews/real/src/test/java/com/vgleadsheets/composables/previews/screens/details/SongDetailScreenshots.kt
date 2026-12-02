package com.vgleadsheets.composables.previews.screens.details

import net.sigmabeta.sage.testing.screenshot.ScreenshotTest
import org.junit.Test

class SongDetailScreenshots : ScreenshotTest() {
    @Test
    fun songDetailScreen() {
        snapshot {
            SongDetail(syntheticWidthClass = widthClass)
        }
    }

    @Test
    fun songDetailScreenLoading() {
        snapshot {
            SongDetailLoading(syntheticWidthClass = widthClass)
        }
    }
}
