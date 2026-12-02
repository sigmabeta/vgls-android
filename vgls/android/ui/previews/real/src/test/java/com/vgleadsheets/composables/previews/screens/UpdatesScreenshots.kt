package com.vgleadsheets.composables.previews.screens

import com.vgleadsheets.composables.previews.screens.lists.UpdateScreen
import com.vgleadsheets.composables.previews.screens.lists.UpdateScreenLoading
import net.sigmabeta.sage.testing.screenshot.ScreenshotTest
import org.junit.Test

class UpdatesScreenshots : ScreenshotTest() {
    @Test
    fun updatesScreen() {
        snapshot {
            UpdateScreen(syntheticWidthClass = widthClass)
        }
    }

    @Test
    fun updatesScreenLoading() {
        snapshot {
            UpdateScreenLoading(syntheticWidthClass = widthClass)
        }
    }
}
