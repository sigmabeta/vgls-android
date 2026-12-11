package com.vgleadsheets.uitest

import kotlin.test.Test

/** Browse's By Game link lists the catalogue's games. */
class GameListScreenTest {
    @Test
    fun gameListScreen_doesntCrash() = runVglsUiTest {
        assertExistsWhenShown("VGLeadSheets")
        clickWhenShown("Browse")
        clickBrowseLink("By Game")
        assertExistsWhenShown("A Curabitur Hendrerit")
    }
}
