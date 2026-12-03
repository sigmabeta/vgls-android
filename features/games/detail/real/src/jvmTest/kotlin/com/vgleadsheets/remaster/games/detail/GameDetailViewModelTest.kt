package com.vgleadsheets.remaster.games.detail

import com.vgleadsheets.analytics.NoopVglsAnalytics
import com.vgleadsheets.database.dao.ComposerDataSource
import com.vgleadsheets.database.dao.DbStatisticsDataSource
import com.vgleadsheets.database.dao.GameDataSource
import com.vgleadsheets.database.dao.SongDataSource
import com.vgleadsheets.database.source.FavoriteComposerDataSource
import com.vgleadsheets.database.source.FavoriteGameDataSource
import com.vgleadsheets.database.source.FavoriteSongDataSource
import com.vgleadsheets.database.source.OfflineComposerDataSource
import com.vgleadsheets.database.source.OfflineGameDataSource
import com.vgleadsheets.database.source.OfflineSongDataSource
import com.vgleadsheets.database.source.OfflineUpdateResultDataSource
import com.vgleadsheets.model.Game
import com.vgleadsheets.repository.ComposerRepository
import com.vgleadsheets.repository.FavoriteRepository
import com.vgleadsheets.repository.GameRepository
import com.vgleadsheets.repository.OfflineRepository
import com.vgleadsheets.repository.SongRepository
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
import net.sigmabeta.sage.time.TimeProvider
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.test.assertSame

@OptIn(ExperimentalCoroutinesApi::class)
class GameDetailViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.viewModel(game: Flow<Game>): GameDetailViewModel {
        val dispatchers = SageDispatchers(dispatcher, dispatcher, dispatcher, dispatcher)
        val nothing: (String) -> Any? = { emptyFlow<Nothing>() }
        val games = stub<GameDataSource>("getOneById" to { game }, fallback = nothing)
        val songs = stub<SongDataSource>(fallback = nothing)
        val composers = stub<ComposerDataSource>(fallback = nothing)
        return GameDetailViewModel(
            idArg = GAME_ID,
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
            songRepository = SongRepository(songs, stub(fallback = nothing), stub(fallback = nothing)),
            gameRepository = GameRepository(games),
            composerRepository = ComposerRepository(composers),
            favoriteRepository = FavoriteRepository(
                songs,
                games,
                composers,
                stub<FavoriteSongDataSource>(fallback = nothing),
                stub<FavoriteGameDataSource>(fallback = nothing),
                stub<FavoriteComposerDataSource>(fallback = nothing),
            ),
            offlineRepository = OfflineRepository(
                songs,
                composers,
                games,
                stub<OfflineSongDataSource>(fallback = nothing),
                stub<OfflineComposerDataSource>(fallback = nothing),
                stub<OfflineGameDataSource>(fallback = nothing),
                stub<OfflineUpdateResultDataSource>(fallback = nothing),
                stub<DbStatisticsDataSource>(fallback = nothing),
                stub<TimeProvider>(fallback = nothing),
            ),
        )
    }

    @Test
    fun `a failure loading the game is shown as an error`() = runTest(dispatcher) {
        val failure = IllegalStateException("disk")
        val viewModel = viewModel(flow { throw failure })

        advanceUntilIdle()

        val state = assertIs<LCE.Error>(viewModel.state.value.game)
        assertSame(failure, state.error)
    }

    @Test
    fun `a cancellation while loading the game is not shown as an error`() = runTest(dispatcher) {
        val viewModel = viewModel(flow { throw CancellationException("source closed") })

        advanceUntilIdle()

        assertIs<LCE.Loading>(viewModel.state.value.game)
    }

    private companion object {
        const val GAME_ID = 7L
    }
}
