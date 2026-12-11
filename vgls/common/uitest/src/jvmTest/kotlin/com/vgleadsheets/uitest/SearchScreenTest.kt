package com.vgleadsheets.uitest

import kotlin.test.Test

/** The Search tab opens the Search screen with its field. */
class SearchScreenTest {
    @Test
    fun searchScreen_doesntCrash() = runVglsUiTest {
        assertExistsWhenShown("VGLeadSheets")
        clickWhenShown("Search")
        assertExistsWhenShown("Search for a song or game…")
    }
}
