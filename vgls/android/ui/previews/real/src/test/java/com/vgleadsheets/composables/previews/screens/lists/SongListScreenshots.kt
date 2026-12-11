package com.vgleadsheets.composables.previews.screens.lists

import net.sigmabeta.sage.testing.screenshot.ScreenshotTest
import org.junit.Test

class SongListScreenshots : ScreenshotTest() {
    @Test
    fun songListScreen() {
        snapshot {
            SongList(syntheticWidthClass = widthClass)
        }
    }

    @Test
    fun songListScreenLoading() {
        snapshot {
            SongListLoading(syntheticWidthClass = widthClass)
        }
    }
}
