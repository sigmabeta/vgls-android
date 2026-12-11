package com.vgleadsheets.remaster.difficulty.list

import com.vgleadsheets.database.dao.TagKeyDataSource
import com.vgleadsheets.database.dao.TagValueDataSource
import com.vgleadsheets.model.tag.TagKey
import com.vgleadsheets.repository.TagRepository
import com.vgleadsheets.analytics.NoopVglsAnalytics
import com.vgleadsheets.testing.stub
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import net.sigmabeta.sage.appcomm.EventDispatcher
import net.sigmabeta.sage.appcomm.EventSink
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.appcomm.SageEvent
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.debug.ShowDebugProvider
import net.sigmabeta.sage.list.DelayManager
import net.sigmabeta.sage.settings.DebugSettingsManager
import net.sigmabeta.sage.testing.FakeStorage
import net.sigmabeta.sage.testing.FakeStringProvider
import net.sigmabeta.sage.testing.RecordingHatchet
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.test.assertSame

@OptIn(ExperimentalCoroutinesApi::class)
class DifficultyListViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.viewModel(keys: Flow<List<TagKey>>): DifficultyListViewModel {
        val dispatchers = SageDispatchers(dispatcher, dispatcher, dispatcher, dispatcher)
        val nothing: (String) -> Any? = { emptyFlow<Nothing>() }
        return DifficultyListViewModel(
            stringProvider = FakeStringProvider.ids(),
            analytics = NoopVglsAnalytics(),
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
            tagRepository = TagRepository(
                stub<TagKeyDataSource>("getAll" to { keys }, fallback = nothing),
                stub<TagValueDataSource>(fallback = nothing),
            ),
        )
    }

    @Test
    fun `a failure loading the difficulty types is shown as an error`() = runTest(dispatcher) {
        val failure = IllegalStateException("disk")
        val viewModel = viewModel(flow { throw failure })

        advanceUntilIdle()

        val state = assertIs<LCE.Error>(viewModel.state.value.difficultyTypes)
        assertSame(failure, state.error)
    }

    @Test
    fun `a cancellation while loading the difficulty types is not shown as an error`() = runTest(dispatcher) {
        val viewModel = viewModel(flow { throw CancellationException("source closed") })

        advanceUntilIdle()

        assertIs<LCE.Loading>(viewModel.state.value.difficultyTypes)
    }
}
