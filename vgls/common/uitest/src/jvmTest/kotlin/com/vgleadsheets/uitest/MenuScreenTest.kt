package com.vgleadsheets.uitest

import kotlin.test.Test

/** The top bar's menu button opens Settings. */
class MenuScreenTest {
    @Test
    fun menuScreen_doesntCrash() = runVglsUiTest {
        assertExistsWhenShown("VGLeadSheets")
        clickContentDescription("Open Settings Menu")
        assertExistsWhenShown("Settings")
    }
}
