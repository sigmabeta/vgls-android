package com.vgleadsheets.composables.previews.screens.lists

import net.sigmabeta.sage.testing.screenshot.ScreenshotTest
import org.junit.Test

class TagValueSongListScreenshots : ScreenshotTest() {
    @Test
    fun tagValueSongListScreen() {
        snapshot {
            TagValueSongList(syntheticWidthClass = widthClass)
        }
    }

    @Test
    fun tagValueSongListScreenLoading() {
        snapshot {
            TagValueSongListLoading(syntheticWidthClass = widthClass)
        }
    }
}
