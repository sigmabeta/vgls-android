package com.vgleadsheets.search

import androidx.lifecycle.viewModelScope
import com.vgleadsheets.model.Composer
import com.vgleadsheets.model.Game
import com.vgleadsheets.model.Song
import com.vgleadsheets.model.history.SearchHistoryEntry
import com.vgleadsheets.nav.Destination
import com.vgleadsheets.repository.SearchRepository
import com.vgleadsheets.viewmodel.VglsViewModel
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.sigmabeta.sage.analytics.Analytics
import net.sigmabeta.sage.analytics.AnalyticsScreen
import net.sigmabeta.sage.appcomm.ActionSink
import net.sigmabeta.sage.appcomm.EventDispatcher
import net.sigmabeta.sage.appcomm.EventSink
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.appcomm.SageEvent
import net.sigmabeta.sage.appcomm.asLce
import net.sigmabeta.sage.appcomm.hasContent
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.debug.ShowDebugProvider
import net.sigmabeta.sage.di.AppScope
import net.sigmabeta.sage.list.DelayManager
import net.sigmabeta.sage.logging.Hatchet
import net.sigmabeta.sage.search.SearchPipeline
import net.sigmabeta.sage.search.SearchTimings
import net.sigmabeta.sage.search.allSettled
import net.sigmabeta.sage.search.anyHasContent
import net.sigmabeta.sage.ui.StringProvider

class SearchViewModel @AssistedInject constructor(
    override val dispatchers: SageDispatchers,
    override val delayManager: DelayManager,
    override val hatchet: Hatchet,
    override val analytics: Analytics,
    override val eventDispatcher: EventDispatcher,
    val stringProvider: StringProvider,
    private val searchRepository: SearchRepository,
    override val showDebugProvider: ShowDebugProvider,
    @Assisted private val textUpdater: (String) -> Unit,
) : VglsViewModel<SearchState>(),
    ActionSink,
    EventSink {
    // Debounce, minimum length, cancelling a superseded search, and recording a query once its own
    // results have settled, however long the search takes.
    private val pipeline = SearchPipeline(
        scope = viewModelScope,
        search = ::searchAll,
        failure = { _, cause -> SearchResults.failed(cause) },
        isSettled = { allSettled(it.songs, it.games, it.composers) },
        hasContent = { anyHasContent(it.songs, it.games, it.composers) },
        record = ::recordInHistory,
        timings = SearchTimings(
            minQueryLength = MINIMUM_LENGTH_QUERY,
            debounceMillis = DEBOUNCE_THRESHOLD,
            historyRecordDelayMillis = DURATION_HISTORY_RECORD,
        ),
    )

    /** The trimmed query last typed, to tell a new query from an edit that only changes whitespace. */
    private var lastTrimmedQuery = ""

    override val screenIdentifier = AnalyticsScreen.SEARCH

    init {
        viewModelScope.launch(dispatchers.main) {
            sendInitAction()
        }
        eventDispatcher.addEventSink(this)
        getSearchHistory()
        observeSubmission()
    }

    override fun initialState() = SearchState()

    override fun sendInitAction() = sendAction(SageAction.InitNoArgs)

    override fun handleAction(action: SageAction) {
        viewModelScope.launch(scheduler.dispatchers.main) {
            hatchet.d("${this.javaClass.simpleName} - Handling action: $action")

            when (action) {
                is SageAction.Resume -> onResume()
                is SageAction.SearchClearClicked -> onSearchClearClicked()
                is SageAction.SearchQueryEntered -> startSearch(action.query)
                is Action.SongClicked -> onSongClicked(action.id)
                is Action.GameClicked -> onGameClicked(action.id)
                is Action.ComposerClicked -> onComposerClicked(action.id)
                is Action.SearchHistoryEntryClicked -> onSearchHistoryEntryClicked(action.query)
                is Action.SearchHistoryEntryRemoveClicked -> searchRepository.removeFromSearchHistory(action.id)
                is SageAction.AppBack -> navigateBack()
            }
        }
    }

    override fun handleEvent(event: SageEvent) {
        viewModelScope.launch(scheduler.dispatchers.main) {
            hatchet.d("${this@SearchViewModel.javaClass.simpleName} - Handling event: $event")
        }
    }

    private fun onResume() {
        emitEvent(SageEvent.ShowUiChrome)
        emitEvent(SageEvent.HideTopBar)
    }

    private fun startSearch(query: String) {
        updateState {
            it.copy(
                searchQuery = query
            )
        }
        pipeline.setQuery(query)

        val trimmed = query.trim()
        if (trimmed == lastTrimmedQuery) return
        lastTrimmedQuery = trimmed

        // Answer a new query at once rather than after the debounce. Back at the query on screen, its
        // results are already known; otherwise sections that found something keep it until the new
        // search answers, and the rest show loading.
        val submission = pipeline.submission.value
        when {
            submission != null && submission.query == trimmed -> showResults(submission.results)
            trimmed.length >= MINIMUM_LENGTH_QUERY -> showResults(null)
        }
    }

    private fun onSearchHistoryEntryClicked(query: String) {
        updateTextField(query)
        startSearch(query)
    }

    private fun onSearchClearClicked() {
        updateTextField("")
        startSearch("")
    }

    private fun onSongClicked(id: Long) {
        emitEvent(
            SageEvent.NavigateTo(
                Destination.SONG_DETAIL.forId(id),
                Destination.SEARCH.template()
            )
        )
    }

    private fun onGameClicked(id: Long) {
        emitEvent(
            SageEvent.NavigateTo(
                Destination.GAME_DETAIL.forId(id),
                Destination.SEARCH.template()
            )
        )
    }

    private fun onComposerClicked(id: Long) {
        emitEvent(
            SageEvent.NavigateTo(
                Destination.COMPOSER_DETAIL.forId(id),
                Destination.SEARCH.template()
            )
        )
    }

    private fun getSearchHistory() {
        updateSearchHistory(LCE.Loading(LOAD_OPERATION_HISTORY))
        searchRepository.getRecentSearches()
            .asLce(LOAD_OPERATION_HISTORY)
            .onEach { updateSearchHistory(it) }
            .runInBackground()
    }

    private fun updateTextField(newText: String) {
        textUpdater(newText)
    }

    private fun observeSubmission() {
        pipeline.submission
            .onEach { submission ->
                if (submission == null) {
                    clearResults()
                } else {
                    showResults(submission.results)
                }
            }
            .launchIn(viewModelScope)
    }

    private fun searchAll(query: String): Flow<SearchResults> {
        val results = combine(
            section(LOAD_OPERATION_SONGS) { searchRepository.searchSongsCombined(query) },
            section(LOAD_OPERATION_GAMES) { searchRepository.searchGamesCombined(query) },
            section(LOAD_OPERATION_COMPOSER) { searchRepository.searchComposersCombined(query) },
            ::SearchResults,
        )
        val possiblyDelayed = if (delayManager.shouldDelay()) {
            results.onStart { delay(DURATION_DEBUG_DELAY) }
        } else {
            results
        }
        return possiblyDelayed.flowOn(dispatchers.disk)
    }

    /** One section's results; a failure fails only that section, and only for this query. */
    private fun <T> section(operation: String, search: () -> Flow<List<T>>): Flow<LCE<List<T>>> =
        flow { emitAll(search()) }.asLce(operation)

    /** Shows [results]; a section not answered yet keeps rows it already shows, or else shows loading. */
    private fun showResults(results: SearchResults?) {
        updateState {
            it.copy(
                songResults = it.songResults.until(results?.songs ?: LCE.Loading(LOAD_OPERATION_SONGS)),
                gameResults = it.gameResults.until(results?.games ?: LCE.Loading(LOAD_OPERATION_GAMES)),
                composerResults = it.composerResults.until(
                    results?.composers ?: LCE.Loading(LOAD_OPERATION_COMPOSER)
                ),
            )
        }
    }

    private fun <T> LCE<List<T>>.until(next: LCE<List<T>>): LCE<List<T>> =
        if (next is LCE.Loading && hasContent()) this else next

    private fun clearResults() {
        hatchet.v("Clearing results")
        updateState {
            it.copy(
                songResults = LCE.Uninitialized,
                gameResults = LCE.Uninitialized,
                composerResults = LCE.Uninitialized,
            )
        }
    }

    private suspend fun recordInHistory(query: String) = withContext(dispatchers.disk) {
        val history = internalUiState.value.searchHistory
        if (history !is LCE.Content) {
            return@withContext
        }

        if (history.data.any { it.query == query }) {
            hatchet.i("Not adding query $query to history because it's already there.")
            return@withContext
        }

        hatchet.d("Adding query $query to history.")
        searchRepository.addToSearchHistory(query)
    }

    private fun updateSearchHistory(searchHistory: LCE<List<SearchHistoryEntry>>) {
        updateState {
            it.copy(
                searchHistory = searchHistory
            )
        }
    }

    private fun navigateBack() {
        eventDispatcher.sendEvent(
            SageEvent.NavigateBack(
                "Search"
            )
        )
    }

    /** What one search found, section by section; each section answers on its own. */
    private class SearchResults(
        val songs: LCE<List<Song>>,
        val games: LCE<List<Game>>,
        val composers: LCE<List<Composer>>,
    ) {
        companion object {
            fun failed(cause: Throwable) = SearchResults(
                LCE.Error(LOAD_OPERATION_SONGS, cause),
                LCE.Error(LOAD_OPERATION_GAMES, cause),
                LCE.Error(LOAD_OPERATION_COMPOSER, cause),
            )
        }
    }

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey(Factory::class)
    @ContributesIntoMap(AppScope::class)
    fun interface Factory : ManualViewModelAssistedFactory {
        fun create(
            @Assisted textUpdater: (String) -> Unit,
        ): SearchViewModel
    }

    companion object {
        private const val DURATION_HISTORY_RECORD = 3_000L
        private const val DURATION_DEBUG_DELAY = 5_000L

        internal const val DEBOUNCE_THRESHOLD = 300L
        internal const val MINIMUM_LENGTH_QUERY = 3

        internal const val LOAD_OPERATION_HISTORY = "search.history"
        internal const val LOAD_OPERATION_COMPOSER = "search.composers"
        internal const val LOAD_OPERATION_SONGS = "search.songs"
        internal const val LOAD_OPERATION_GAMES = "search.games"
    }
}
