package com.vgleadsheets.remaster.favorites

import com.vgleadsheets.database.dao.ComposerDataSource
import com.vgleadsheets.database.dao.GameDataSource
import com.vgleadsheets.database.dao.SongDataSource
import com.vgleadsheets.database.source.FavoriteComposerDataSource
import com.vgleadsheets.database.source.FavoriteGameDataSource
import com.vgleadsheets.database.source.FavoriteSongDataSource
import com.vgleadsheets.model.history.Favorite
import com.vgleadsheets.repository.FavoriteRepository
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
class FavoritesViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.viewModel(songs: Flow<List<Favorite>>): FavoritesViewModel {
        val dispatchers = SageDispatchers(dispatcher, dispatcher, dispatcher, dispatcher)
        val nothing: (String) -> Any? = { emptyFlow<Nothing>() }
        return FavoritesViewModel(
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
            favoriteRepository = FavoriteRepository(
                stub<SongDataSource>(fallback = nothing),
                stub<GameDataSource>(fallback = nothing),
                stub<ComposerDataSource>(fallback = nothing),
                stub<FavoriteSongDataSource>("getAll" to { songs }, fallback = nothing),
                stub<FavoriteGameDataSource>(fallback = nothing),
                stub<FavoriteComposerDataSource>(fallback = nothing),
            ),
        )
    }

    @Test
    fun `a failure loading the favorite songs is shown as an error`() = runTest(dispatcher) {
        val failure = IllegalStateException("disk")
        val viewModel = viewModel(flow { throw failure })

        advanceUntilIdle()

        val state = assertIs<LCE.Error>(viewModel.state.value.favoriteSongs)
        assertSame(failure, state.error)
    }

    @Test
    fun `a cancellation while loading the favorite songs is not shown as an error`() = runTest(dispatcher) {
        val viewModel = viewModel(flow { throw CancellationException("source closed") })

        advanceUntilIdle()

        assertIs<LCE.Loading>(viewModel.state.value.favoriteSongs)
    }
}
