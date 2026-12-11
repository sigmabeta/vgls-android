package com.vgleadsheets.composables.previews.screens.lists

import net.sigmabeta.sage.testing.screenshot.ScreenshotTest
import org.junit.Test

class OfflineContentScreenshots : ScreenshotTest() {
    @Test
    fun offlineContentListScreen() {
        snapshot {
            OfflineContentList(syntheticWidthClass = widthClass)
        }
    }

    @Test
    fun offlineContentListScreenLoading() {
        snapshot {
            OfflineContentListLoading(syntheticWidthClass = widthClass)
        }
    }
}
