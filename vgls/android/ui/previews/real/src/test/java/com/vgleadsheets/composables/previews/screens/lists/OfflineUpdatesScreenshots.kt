package com.vgleadsheets.composables.previews.screens.lists

import net.sigmabeta.sage.testing.screenshot.ScreenshotTest
import org.junit.Test

class OfflineUpdatesScreenshots : ScreenshotTest() {
    @Test
    fun offlineUpdatesListScreen() {
        snapshot {
            OfflineUpdatesList(syntheticWidthClass = widthClass)
        }
    }

    @Test
    fun offlineUpdatesListScreenLoading() {
        snapshot {
            OfflineUpdatesListLoading(syntheticWidthClass = widthClass)
        }
    }

    @Test
    fun offlineUpdatesListScreenEmpty() {
        snapshot {
            OfflineUpdatesListEmpty(syntheticWidthClass = widthClass)
        }
    }

    @Test
    fun offlineUpdatesListScreenError() {
        snapshot {
            OfflineUpdatesListError(syntheticWidthClass = widthClass)
        }
    }
}
