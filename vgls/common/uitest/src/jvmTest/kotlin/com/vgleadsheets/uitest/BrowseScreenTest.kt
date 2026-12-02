package com.vgleadsheets.uitest

import kotlin.test.Test

/** The Browse tab opens the Browse screen and its links. */
class BrowseScreenTest {
    @Test
    fun browseScreen_doesntCrash() = runVglsUiTest {
        assertExistsWhenShown("VGLeadSheets")
        clickWhenShown("Browse")
        assertExistsWhenShown("All Sheets")
    }
}
