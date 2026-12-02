package com.vgleadsheets.settings.display

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import net.sigmabeta.sage.settings.ThemeMode
import net.sigmabeta.sage.testing.FakeStorage
import kotlin.test.Test
import kotlin.test.assertEquals

class ThemeManagerTest {
    @Test
    fun `every stored value reads as the mode it always did`() = runTest {
        val expected = mapOf(
            "LIGHT" to ThemeMode.LIGHT,
            "DARK" to ThemeMode.DARK,
            "SYSTEM" to ThemeMode.SYSTEM,
            "light" to ThemeMode.SYSTEM,
            "Dark" to ThemeMode.SYSTEM,
            "" to ThemeMode.SYSTEM,
            " DARK" to ThemeMode.SYSTEM,
            "AUTO" to ThemeMode.SYSTEM,
            "1" to ThemeMode.SYSTEM,
        )
        expected.forEach { (stored, mode) ->
            val storage = FakeStorage(mapOf("setting.display.theme" to stored))
            assertEquals(mode, ThemeManager(storage).themeModeFlow().first(), "'$stored'")
        }
    }

    @Test
    fun `a missing value reads as the system mode`() = runTest {
        assertEquals(ThemeMode.SYSTEM, ThemeManager(FakeStorage()).themeModeFlow().first())
    }

    @Test
    fun `a chosen mode is saved by name under the original key`() = runTest {
        ThemeMode.entries.forEach { mode ->
            val storage = FakeStorage()
            ThemeManager(storage).setThemeMode(mode)
            assertEquals(mode.name, storage.raw("setting.display.theme"))
        }
    }
}
