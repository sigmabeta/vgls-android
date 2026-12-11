package com.vgleadsheets.notif

import com.vgleadsheets.strings.VglsStringId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import net.sigmabeta.sage.appcomm.GenericAction
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private val STATE_SERIALIZER = net.sigmabeta.sage.notif.NotifState.serializer(
    VglsStringId.serializer(),
    NotifCategory.serializer(),
)

@OptIn(ExperimentalCoroutinesApi::class)
class NotifManagerTest {
    private fun TestScope.managerOver(storage: FakeStorage): NotifManager =
        createManager(storage, CoroutineScope(StandardTestDispatcher(testScheduler)))

    private fun NotifManager.ids() = notifState.value.notifs.keys

    private fun storedIdsOf(raw: String): Set<Long> =
        Json.parseToJsonElement(raw).jsonObject["notifs"]?.jsonObject?.keys.orEmpty().map { it.toLong() }.toSet()

    private fun storedIds(storage: FakeStorage) = storedIdsOf(assertNotNull(storage.stored))

    private fun storageHolding(vararg notifs: Notif): FakeStorage {
        val storage = FakeStorage()
        val state = NotifState(notifs.associateBy { it.id })
        storage.saveString(STORED_KEY, Json.encodeToString(STATE_SERIALIZER, state))
        storage.saves.clear()
        return storage
    }

    @Test
    fun `one-time notifs from a previous launch are removed at startup`() = runTest {
        val storage = storageHolding(notif(1L, isOneTime = true), notif(2L, isOneTime = false))

        val manager = managerOver(storage)
        advanceUntilIdle()

        assertEquals(setOf(2L), manager.ids())
        assertEquals(setOf(2L), storedIds(storage))
    }

    @Test
    fun `startup never overwrites stored notifs before they have loaded`() = runTest {
        val storage = storageHolding(notif(2L, isOneTime = false))
        storage.holdFirstRead = true

        val manager = managerOver(storage)
        advanceUntilIdle()
        assertTrue(storage.saves.none { storedIdsOf(it).isEmpty() }, "saved an empty state before load")

        storage.releaseFirstRead()
        advanceUntilIdle()

        assertEquals(setOf(2L), manager.ids())
        assertEquals(setOf(2L), storedIds(storage))
    }

    @Test
    fun `two quick adds are both kept`() = runTest {
        val storage = FakeStorage()
        val manager = managerOver(storage)
        advanceUntilIdle()

        manager.addNotif(notif(1L))
        manager.addNotif(notif(2L))
        advanceUntilIdle()

        assertEquals(setOf(1L, 2L), manager.ids())
        assertEquals(setOf(1L, 2L), storedIds(storage))
    }

    @Test
    fun `an added notif shows up in state and a removed one goes`() = runTest {
        val manager = managerOver(FakeStorage())
        advanceUntilIdle()

        manager.addNotif(notif(1L))
        advanceUntilIdle()
        assertEquals(setOf(1L), manager.ids())

        manager.removeNotif(1L)
        advanceUntilIdle()
        assertFalse(manager.ids().contains(1L))
    }

    @Test
    fun `stored json written by the earlier version still loads`() = runTest {
        // Literally what the earlier implementation wrote: no encoded defaults, so a null action is
        // omitted and a GenericAction carries only its non-null fields.
        val oldJson = "{\"notifs\":{" +
            "\"7\":{\"id\":7,\"title\":\"ERROR_DB_UPDATE\",\"description\":\"Broke\"," +
            "\"actionLabel\":\"Try again\",\"category\":\"ERROR\",\"isOneTime\":false," +
            "\"action\":{\"type\":\"RefreshDbClicked\"}}," +
            "\"8\":{\"id\":8,\"title\":\"NOTIF_TITLE_APP_UPDATE_DEFAULT\"," +
            "\"description\":\"Gone next launch\",\"actionLabel\":\"See what's new\"," +
            "\"category\":\"APP_UPDATE\",\"isOneTime\":true}," +
            "\"9\":{\"id\":9,\"title\":\"ERROR_API_UPDATE\",\"description\":\"Kept, no action\"," +
            "\"actionLabel\":\"Try again\",\"category\":\"ERROR\",\"isOneTime\":false}}}"

        val manager = managerOver(FakeStorage(oldJson))
        advanceUntilIdle()

        assertEquals(
            mapOf(
                7L to Notif(
                    id = 7L,
                    title = VglsStringId.ERROR_DB_UPDATE,
                    description = "Broke",
                    actionLabel = "Try again",
                    category = NotifCategory.ERROR,
                    isOneTime = false,
                    action = GenericAction(type = "RefreshDbClicked"),
                ),
                9L to Notif(
                    id = 9L,
                    title = VglsStringId.ERROR_API_UPDATE,
                    description = "Kept, no action",
                    actionLabel = "Try again",
                    category = NotifCategory.ERROR,
                    isOneTime = false,
                ),
            ),
            manager.notifState.value.notifs,
        )
    }
}
