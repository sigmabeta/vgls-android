package com.vgleadsheets.uitest

import kotlin.test.Test

/** A composer in the By Composer list opens its detail screen. */
class ComposerDetailScreenTest {
    @Test
    fun composerDetailScreen_doesntCrash() = runVglsUiTest {
        assertExistsWhenShown("VGLeadSheets")
        clickWhenShown("Browse")
        clickBrowseLink("By Composer")
        clickWhenShown("Alona Franco")
        assertExistsWhenShown("Alona Franco")
    }
}
