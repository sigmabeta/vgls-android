package com.vgleadsheets.uitest

import kotlin.test.Test

/** Browse's By Composer link lists the catalogue's composers. */
class ComposerListScreenTest {
    @Test
    fun composerListScreen_doesntCrash() = runVglsUiTest {
        assertExistsWhenShown("VGLeadSheets")
        clickWhenShown("Browse")
        clickBrowseLink("By Composer")
        assertExistsWhenShown("Alona Franco")
    }
}
