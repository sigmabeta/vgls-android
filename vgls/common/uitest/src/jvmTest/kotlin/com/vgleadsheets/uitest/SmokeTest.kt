package com.vgleadsheets.uitest

import kotlin.test.Test

/** The shell starts on Home over the test graph. */
class SmokeTest {
    @Test
    fun launchScreen_doesntCrash() = runVglsUiTest {
        assertExistsWhenShown("VGLeadSheets")
    }
}
