package com.vgleadsheets.remaster.composers.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vgleadsheets.analytics.VglsAnalyticsScreen
import com.vgleadsheets.model.Composer
import com.vgleadsheets.nav.Destination
import com.vgleadsheets.repository.ComposerRepository
import com.vgleadsheets.viewmodel.list.VglsListViewModel
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.withContext
import net.sigmabeta.sage.analytics.Analytics
import net.sigmabeta.sage.appcomm.EventDispatcher
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.appcomm.SageEvent
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.debug.ShowDebugProvider
import net.sigmabeta.sage.di.AppScope
import net.sigmabeta.sage.list.DelayManager
import net.sigmabeta.sage.list.PagedWindowController
import net.sigmabeta.sage.list.PaginationType
import net.sigmabeta.sage.logging.Hatchet
import net.sigmabeta.sage.ui.StringProvider

/**
 * The browse composers grid. Loads a name-ordered window one page at a time (SAGE's
 * [SageAction.LoadMoreRequested]/[SageAction.LoadPreviousRequested]) instead of the whole catalog, so
 * only the pages the user has scrolled to are in memory.
 */
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
@ViewModelKey
class ComposerListViewModel @Inject constructor(
    override val stringProvider: StringProvider,
    override val analytics: Analytics,
    override val hatchet: Hatchet,
    override val dispatchers: SageDispatchers,
    override val delayManager: DelayManager,
    override val eventDispatcher: EventDispatcher,
    override val showDebugProvider: ShowDebugProvider,
    private val composerRepository: ComposerRepository,
) : VglsListViewModel<State>() {
    override val screenIdentifier = VglsAnalyticsScreen.LIST_COMPOSER

    override fun initialState() = State()

    private val paging = PagedWindowController<Composer>(
        scope = viewModelScope,
        operationName = LOAD_OPERATION_NAME,
        pageSize = PaginationType.DEFAULT_PAGE_SIZE,
        idOf = { it.id },
    ) { offset, limit ->
        LCE.Content(
            withContext(dispatchers.disk) { composerRepository.getComposersPage(limit = limit, offset = offset) }
        )
    }

    init {
        paging.windows
            .onEach { window -> updateState { it.copy(window = window) } }
            .launchIn(viewModelScope)

        sendAction(SageAction.InitNoArgs)
    }

    override fun handleAction(action: SageAction) {
        if (paging.handleAction(action)) return

        when (action) {
            is Action.ComposerClicked -> onComposerClicked(action.id)
            else -> Unit
        }
    }

    private fun onComposerClicked(id: Long) {
        emitEvent(
            SageEvent.NavigateTo(
                Destination.COMPOSER_DETAIL.forId(id),
                Destination.COMPOSERS_LIST.name
            )
        )
    }

    private companion object {
        const val LOAD_OPERATION_NAME = "composers.list"
    }
}
