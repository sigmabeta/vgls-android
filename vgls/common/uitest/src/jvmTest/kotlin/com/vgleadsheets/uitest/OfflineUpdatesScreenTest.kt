package com.vgleadsheets.uitest

import kotlin.test.Test

/** Settings' Offline Update History opens the empty history. */
class OfflineUpdatesScreenTest {
    @Test
    fun offlineUpdatesScreen_doesntCrash() = runVglsUiTest {
        assertExistsWhenShown("VGLeadSheets")
        clickContentDescription("Open Settings Menu")
        clickWhenShown("Offline Update History")
        assertExistsWhenShown("No offline sync runs yet.")
    }
}
