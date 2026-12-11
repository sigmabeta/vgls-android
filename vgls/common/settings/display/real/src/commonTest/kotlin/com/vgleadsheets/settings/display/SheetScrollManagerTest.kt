package com.vgleadsheets.settings.display

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import net.sigmabeta.sage.testing.FakeStorage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SheetScrollManagerTest {
    private val key = "setting.display.sheet_scroll_free_portrait"

    @Test
    fun `a missing value reads as paging`() = runTest {
        assertFalse(SheetScrollManager(FakeStorage()).scrollFreelyInPortraitFlow().first())
    }

    @Test
    fun `a saved value is read back under the original key`() = runTest {
        val storage = FakeStorage()
        val manager = SheetScrollManager(storage)

        manager.setScrollFreelyInPortrait(true)
        assertEquals("true", storage.raw(key))
        assertTrue(manager.scrollFreelyInPortraitFlow().first())

        manager.setScrollFreelyInPortrait(false)
        assertEquals("false", storage.raw(key))
        assertFalse(manager.scrollFreelyInPortraitFlow().first())
    }

    @Test
    fun `stored text that is not a boolean reads as paging`() = runTest {
        listOf("yes", "TRUE", "1", "").forEach { stored ->
            val storage = FakeStorage(mapOf(key to stored))
            assertFalse(
                SheetScrollManager(storage).scrollFreelyInPortraitFlow().first(),
                "'$stored'"
            )
        }
    }
}
