package com.vgleadsheets.settings.display

import net.sigmabeta.sage.storage.common.Storage
import net.sigmabeta.sage.storage.common.booleanFlow
import net.sigmabeta.sage.storage.common.saveBoolean

class SheetScrollManager(
    private val storage: Storage
) {
    fun setScrollFreelyInPortrait(value: Boolean) = setBoolean(SETTING_SCROLL_FREE_PORTRAIT, value)

    fun scrollFreelyInPortraitFlow() = getBoolean(SETTING_SCROLL_FREE_PORTRAIT, DEFAULT_SCROLL_FREE_PORTRAIT)

    private fun setBoolean(key: String, value: Boolean) = storage.saveBoolean(key, value)

    private fun getBoolean(key: String, default: Boolean) = storage.booleanFlow(key, default)

    companion object {
        // Paging, the safe default: one page per swipe in portrait.
        private const val DEFAULT_SCROLL_FREE_PORTRAIT = false
        private const val SETTING_SCROLL_FREE_PORTRAIT = "setting.display.sheet_scroll_free_portrait"
    }
}
