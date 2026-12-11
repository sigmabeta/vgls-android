package com.vgleadsheets.uitest

import kotlin.test.Test

/** Browse's Offline-available link opens the empty offline screen. */
class OfflineContentScreenTest {
    @Test
    fun offlineContentScreen_doesntCrash() = runVglsUiTest {
        assertExistsWhenShown("VGLeadSheets")
        clickWhenShown("Browse")
        clickBrowseLink("Offline-available")
        assertExistsWhenShown(
            "Games, songs, and composers that you've asked to keep available offline. " +
                "Once you've marked some, they'll be here.",
        )
    }
}
