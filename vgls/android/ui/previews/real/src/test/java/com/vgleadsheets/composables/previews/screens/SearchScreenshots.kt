package com.vgleadsheets.composables.previews.screens

import net.sigmabeta.sage.testing.screenshot.ScreenshotTest
import org.junit.Test

class SearchScreenshots : ScreenshotTest() {
    @Test
    fun searchScreen() {
        snapshot {
            SearchScreen(syntheticWidthClass = widthClass)
        }
    }

    @Test
    fun searchScreenLoading() {
        snapshot {
            SearchScreenLoading(syntheticWidthClass = widthClass)
        }
    }

    @Test
    fun searchScreenHistory() {
        snapshot {
            SearchScreenHistory(syntheticWidthClass = widthClass)
        }
    }

    @Test
    fun searchScreenHistoryLoading() {
        snapshot {
            SearchScreenLoadingHistory(syntheticWidthClass = widthClass)
        }
    }
}
