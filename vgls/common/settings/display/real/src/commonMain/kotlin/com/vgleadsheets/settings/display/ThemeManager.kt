package com.vgleadsheets.settings.display

import net.sigmabeta.sage.settings.ThemeMode
import net.sigmabeta.sage.storage.common.Storage
import net.sigmabeta.sage.storage.common.enumFlow
import net.sigmabeta.sage.storage.common.saveEnum

class ThemeManager(
    private val storage: Storage
) {
    fun setThemeMode(mode: ThemeMode) = storage.saveEnum(SETTING_THEME_MODE, mode)

    fun themeModeFlow() = storage.enumFlow(SETTING_THEME_MODE, ThemeMode.DEFAULT)

    companion object {
        private const val SETTING_THEME_MODE = "setting.display.theme"
    }
}
