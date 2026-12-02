package com.vgleadsheets.uitest

import kotlin.test.Test

/** Browse's All Sheets link lists the catalogue's songs. */
class SongListScreenTest {
    @Test
    fun songListScreen_doesntCrash() = runVglsUiTest {
        assertExistsWhenShown("VGLeadSheets")
        clickWhenShown("Browse")
        clickBrowseLink("All Sheets")
        assertExistsWhenShown("Amet")
    }
}
