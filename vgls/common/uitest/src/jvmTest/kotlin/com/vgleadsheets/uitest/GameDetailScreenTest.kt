package com.vgleadsheets.uitest

import kotlin.test.Test

/** A game in the By Game list opens its detail screen. */
class GameDetailScreenTest {
    @Test
    fun gameDetailScreen_doesntCrash() = runVglsUiTest {
        assertExistsWhenShown("VGLeadSheets")
        clickWhenShown("Browse")
        clickBrowseLink("By Game")
        clickWhenShown("A Curabitur Hendrerit")
        assertExistsWhenShown("A Curabitur Hendrerit")
    }
}
