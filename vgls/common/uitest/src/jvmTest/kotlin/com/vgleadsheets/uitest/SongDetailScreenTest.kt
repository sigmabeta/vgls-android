package com.vgleadsheets.uitest

import kotlin.test.Test

/** A song in the All Sheets list opens its detail screen. */
class SongDetailScreenTest {
    @Test
    fun songDetailScreen_doesntCrash() = runVglsUiTest {
        assertExistsWhenShown("VGLeadSheets")
        clickWhenShown("Browse")
        clickBrowseLink("All Sheets")
        clickWhenShown("Amet")
        assertExistsWhenShown("Amet")
    }
}
