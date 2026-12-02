package com.vgleadsheets.uitest

import kotlin.test.Test

/** Browse's Favorites link opens the empty Favorites screen. */
class FavoriteScreenTest {
    @Test
    fun favoriteScreen_doesntCrash() = runVglsUiTest {
        assertExistsWhenShown("VGLeadSheets")
        clickWhenShown("Browse")
        clickBrowseLink("Favorites")
        assertExistsWhenShown("Add a game, song, or composer to your favorites to find them here quickly.")
    }
}
