package com.vgleadsheets.remaster.composers.list

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import net.sigmabeta.sage.appcomm.EventDispatcher
import net.sigmabeta.sage.appcomm.EventSink
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.appcomm.SageEvent
import net.sigmabeta.sage.components.LoadingItemListModel
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.debug.ShowDebugProvider
import net.sigmabeta.sage.list.DelayManager
import net.sigmabeta.sage.list.PaginationType
import net.sigmabeta.sage.settings.DebugSettingsManager
import net.sigmabeta.sage.testing.FakeAnalytics
import net.sigmabeta.sage.testing.FakeStorage
import net.sigmabeta.sage.testing.FakeStringProvider
import net.sigmabeta.sage.testing.RecordingHatchet
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ComposerListViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val pageSize = PaginationType.DEFAULT_PAGE_SIZE

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.viewModel(source: FakeDataSource): ComposerListViewModel {
        val dispatchers = SageDispatchers(dispatcher, dispatcher, dispatcher, dispatcher)
        return ComposerListViewModel(
            stringProvider = FakeStringProvider.ids(),
            analytics = FakeAnalytics(),
            hatchet = RecordingHatchet(),
            dispatchers = dispatchers,
            delayManager = object : DelayManager {
                override fun shouldDelay() = false
            },
            eventDispatcher = object : EventDispatcher {
                override val sendEvent: (SageEvent) -> Unit = {}

                override fun addEventSink(sink: EventSink) = Unit

                override fun removeEventSink(sink: EventSink) = Unit
            },
            showDebugProvider = ShowDebugProvider(DebugSettingsManager(FakeStorage()), backgroundScope, dispatchers),
            composerRepository = repository(source),
        ).also {
            // Start deriving the screen now, as the UI does on its first read.
            it.uiStateActual
        }
    }

    private fun ComposerListViewModel.itemIds() = uiStateActual.value.listItems.map { it.dataId }

    private fun ComposerListViewModel.loaders() = uiStateActual.value.listItems
        .filterIsInstance<LoadingItemListModel>()
        .map { it.loadOperationName }

    private fun ids(range: IntRange) = range.map { it.toLong() }

    @Test
    fun `the first page and later pages are shown in order`() = runTest(dispatcher) {
        val source = FakeDataSource { offset, limit -> rows(offset, limit) }
        val viewModel = viewModel(source)
        advanceUntilIdle()

        viewModel.sendAction(SageAction.LoadMoreRequested)
        advanceUntilIdle()

        assertEquals(ids(0 until pageSize * 2), viewModel.itemIds())
        assertEquals(listOf(0 to pageSize, pageSize to pageSize), source.requests)
    }

    @Test
    fun `a row that two pages both return is shown once`() = runTest(dispatcher) {
        // The second page starts with the last row of the first, as when the table changes between pages.
        val source = FakeDataSource { offset, limit ->
            if (offset == 0) rows(0, limit) else rows(pageSize - 1, limit)
        }
        val viewModel = viewModel(source)
        advanceUntilIdle()

        viewModel.sendAction(SageAction.LoadMoreRequested)
        advanceUntilIdle()

        assertEquals(ids(0 until pageSize * 2 - 1), viewModel.itemIds())
    }

    @Test
    fun `a failed page leaves the rows and no loader, and the next trigger retries it`() = runTest(dispatcher) {
        var failing = false
        val source = FakeDataSource { offset, limit ->
            if (offset > 0 && failing) error("disk")
            rows(offset, limit)
        }
        val viewModel = viewModel(source)
        advanceUntilIdle()

        failing = true
        viewModel.sendAction(SageAction.LoadMoreRequested)
        advanceUntilIdle()

        assertEquals(ids(0 until pageSize), viewModel.itemIds())
        assertTrue(viewModel.loaders().isEmpty(), "loaders: ${viewModel.loaders()}")

        failing = false
        viewModel.sendAction(SageAction.LoadMoreRequested)
        advanceUntilIdle()

        assertEquals(ids(0 until pageSize * 2), viewModel.itemIds())
    }

    @Test
    fun `a trigger while a page is loading is ignored`() = runTest(dispatcher) {
        val source = FakeDataSource { offset, limit -> rows(offset, limit) }
        val viewModel = viewModel(source)
        advanceUntilIdle()

        viewModel.sendAction(SageAction.LoadMoreRequested)
        viewModel.sendAction(SageAction.LoadMoreRequested)
        advanceUntilIdle()

        assertEquals(2, source.requests.size)
    }

    @Test
    fun `a short first page ends paging`() = runTest(dispatcher) {
        val source = FakeDataSource { offset, _ -> rows(offset, 3) }
        val viewModel = viewModel(source)
        advanceUntilIdle()

        viewModel.sendAction(SageAction.LoadMoreRequested)
        advanceUntilIdle()

        assertEquals(ids(0 until 3), viewModel.itemIds())
        assertEquals(1, source.requests.size)
    }
}
