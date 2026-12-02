package com.vgleadsheets.search

import com.vgleadsheets.database.dao.ComposerAliasDataSource
import com.vgleadsheets.database.dao.ComposerDataSource
import com.vgleadsheets.database.dao.GameAliasDataSource
import com.vgleadsheets.database.dao.GameDataSource
import com.vgleadsheets.database.dao.SongAliasDataSource
import com.vgleadsheets.database.dao.SongDataSource
import com.vgleadsheets.database.source.SearchHistoryDataSource
import com.vgleadsheets.model.Composer
import com.vgleadsheets.model.Game
import com.vgleadsheets.model.Song
import com.vgleadsheets.model.alias.ComposerAlias
import com.vgleadsheets.model.alias.GameAlias
import com.vgleadsheets.model.alias.SongAlias
import com.vgleadsheets.model.history.SearchHistoryEntry
import com.vgleadsheets.repository.SearchRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import net.sigmabeta.sage.appcomm.EventDispatcher
import net.sigmabeta.sage.appcomm.EventSink
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.appcomm.SageEvent
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.debug.ShowDebugProvider
import net.sigmabeta.sage.list.DelayManager
import net.sigmabeta.sage.settings.DebugSettingsManager
import net.sigmabeta.sage.testing.FakeAnalytics
import net.sigmabeta.sage.testing.FakeStorage
import net.sigmabeta.sage.testing.FakeStringProvider
import net.sigmabeta.sage.testing.RecordingHatchet
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    /** Search history as the database keeps it: [add] shows up in [getRecentEntries]. */
    private class FakeHistory(vararg queries: String) : SearchHistoryDataSource {
        val entries = MutableStateFlow(queries.mapIndexed { i, q -> SearchHistoryEntry(i.toLong(), q, 0L) })
        val added = mutableListOf<String>()

        override suspend fun add(model: SearchHistoryEntry) {
            added += model.query
            entries.value = entries.value + model.copy(id = entries.value.size.toLong())
        }

        override suspend fun removeEntry(id: Long) {
            entries.value = entries.value.filterNot { it.id == id }
        }

        override fun getRecentEntries(): Flow<List<SearchHistoryEntry>> = entries
    }

    private class Fixture(
        val history: FakeHistory,
        val viewModel: SearchViewModel,
    )

    /** [games] answers a game search for the query as typed; songs and composers find nothing. */
    private fun TestScope.fixture(
        history: FakeHistory = FakeHistory(),
        games: (String) -> Flow<List<Game>>,
    ): Fixture {
        val dispatchers = SageDispatchers(dispatcher, dispatcher, dispatcher, dispatcher)
        val repository = SearchRepository(
            searchHistoryDataSource = history,
            songDataSource = object : SongDataSource by unused() {
                override fun searchByName(name: String): Flow<List<Song>> = flowOf(emptyList())
            },
            songAliasDataSource = object : SongAliasDataSource by unused() {
                override fun searchByName(name: String): Flow<List<SongAlias>> = flowOf(emptyList())
            },
            gameDataSource = object : GameDataSource by unused() {
                override fun searchByName(name: String): Flow<List<Game>> = games(name.trim('%'))
            },
            gameAliasDataSource = object : GameAliasDataSource by unused() {
                override fun searchByName(name: String): Flow<List<GameAlias>> = flowOf(emptyList())
            },
            composerDataSource = object : ComposerDataSource by unused() {
                override fun searchByName(name: String): Flow<List<Composer>> = flowOf(emptyList())
            },
            composerAliasDataSource = object : ComposerAliasDataSource by unused() {
                override fun searchByName(name: String): Flow<List<ComposerAlias>> = flowOf(emptyList())
            },
        )
        val viewModel = SearchViewModel(
            dispatchers = dispatchers,
            delayManager = object : DelayManager {
                override fun shouldDelay() = false
            },
            hatchet = RecordingHatchet(),
            analytics = FakeAnalytics(),
            eventDispatcher = object : EventDispatcher {
                override val sendEvent: (SageEvent) -> Unit = {}

                override fun addEventSink(sink: EventSink) = Unit

                override fun removeEventSink(sink: EventSink) = Unit
            },
            stringProvider = FakeStringProvider.ids(),
            searchRepository = repository,
            showDebugProvider = ShowDebugProvider(DebugSettingsManager(FakeStorage()), backgroundScope, dispatchers),
            textUpdater = {},
        )
        return Fixture(history, viewModel)
    }

    private fun game(id: Long, name: String) = Game(
        id = id,
        name = name,
        songs = null,
        hasVocalSongs = false,
        songCount = 1,
        photoUrl = null,
        sheetsPlayed = 0,
        isFavorite = false,
        isAvailableOffline = false,
    )

    private fun SearchViewModel.type(query: String) = sendAction(SageAction.SearchQueryEntered(query))

    @Test
    fun `a search that finds something is recorded in the history`() = runTest(dispatcher) {
        val f = fixture { flowOf(listOf(game(1, it))) }
        advanceUntilIdle()

        f.viewModel.type("zelda")
        advanceUntilIdle()

        assertEquals(listOf("zelda"), f.history.added)
    }

    @Test
    fun `a search slower than the history delay is recorded when its results arrive`() = runTest(dispatcher) {
        val f = fixture {
            flow {
                delay(10_000)
                emit(listOf(game(1, it)))
            }
        }
        advanceUntilIdle()

        f.viewModel.type("zelda")
        advanceUntilIdle()

        assertEquals(listOf("zelda"), f.history.added)
    }

    @Test
    fun `a search that finds nothing is not recorded`() = runTest(dispatcher) {
        val f = fixture { flowOf(emptyList()) }
        advanceUntilIdle()

        f.viewModel.type("zelda")
        advanceUntilIdle()

        assertEquals(emptyList(), f.history.added)
    }

    @Test
    fun `a query already in the history is not recorded again`() = runTest(dispatcher) {
        val f = fixture(FakeHistory("zelda")) { flowOf(listOf(game(1, it))) }
        advanceUntilIdle()

        f.viewModel.type("zelda")
        advanceUntilIdle()

        assertEquals(emptyList(), f.history.added)
    }

    @Test
    fun `while a new query loads, a section that found something keeps its rows and the rest show loading`() =
        runTest(dispatcher) {
            val f = fixture { query ->
                flow {
                    if (query != "zel") delay(10_000)
                    emit(listOf(game(1, query)))
                }
            }
            f.viewModel.type("zel")
            advanceUntilIdle()

            // Before the debounce fires: the sections that found nothing show loading at once.
            f.viewModel.type("zeld")
            advanceTimeBy(100)
            runCurrent()

            val state = f.viewModel.uiState.value
            assertEquals(LCE.Content(listOf(game(1, "zel"))), state.gameResults)
            assertIs<LCE.Loading>(state.songResults)
            assertIs<LCE.Loading>(state.composerResults)

            // The new game search is under way; the old games stay until it answers.
            advanceTimeBy(1_000)
            runCurrent()
            assertEquals(LCE.Content(listOf(game(1, "zel"))), f.viewModel.uiState.value.gameResults)

            advanceUntilIdle()
            assertEquals(LCE.Content(listOf(game(1, "zeld"))), f.viewModel.uiState.value.gameResults)
        }

    @Test
    fun `clearing the box drops the results`() = runTest(dispatcher) {
        val f = fixture { flowOf(listOf(game(1, it))) }
        f.viewModel.type("zelda")
        advanceUntilIdle()

        f.viewModel.sendAction(SageAction.SearchClearClicked)
        advanceUntilIdle()

        val state = f.viewModel.uiState.value
        assertEquals("", state.searchQuery)
        assertEquals(LCE.Uninitialized, state.gameResults)
        assertEquals(LCE.Uninitialized, state.songResults)
        assertEquals(LCE.Uninitialized, state.composerResults)
    }
}
