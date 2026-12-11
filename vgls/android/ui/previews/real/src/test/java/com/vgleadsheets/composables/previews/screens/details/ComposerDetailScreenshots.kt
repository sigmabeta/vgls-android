package com.vgleadsheets.composables.previews.screens.details

import net.sigmabeta.sage.testing.screenshot.ScreenshotTest
import org.junit.Test

class ComposerDetailScreenshots : ScreenshotTest() {
    @Test
    fun composerDetailScreen() {
        snapshot {
            ComposerDetail(syntheticWidthClass = widthClass)
        }
    }

    @Test
    fun composerDetailScreenWithPhoto() {
        snapshot {
            ComposerDetailWithPhoto(syntheticWidthClass = widthClass)
        }
    }

    @Test
    fun composerDetailScreenLoading() {
        snapshot {
            ComposerDetailLoading(syntheticWidthClass = widthClass)
        }
    }
}
