package com.vgleadsheets.viewmodel.list

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import net.sigmabeta.sage.appcomm.EventDispatcher
import net.sigmabeta.sage.appcomm.EventSink
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.appcomm.SageEvent
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.debug.ShowDebugProvider
import net.sigmabeta.sage.list.DelayManager
import net.sigmabeta.sage.list.ListState
import net.sigmabeta.sage.list.ListViewModel
import net.sigmabeta.sage.list.SageScheduler
import net.sigmabeta.sage.logging.Hatchet

/**
 * Base for VGLS list/grid screens: SAGE's [ListViewModel] plus VGLS's own event bus.
 *
 * SAGE's base keeps one-shot events in [uiEvents] and replays none. VGLS's navigation, snackbars and
 * chrome run through one app-wide [EventDispatcher], so this class forwards [uiEvents] to it. The
 * forwarder is started before the first event is sent, so none is dropped for lack of a collector.
 *
 * Screens send [SageAction.Resume] for every new title, and SAGE's base passes only the first one of a
 * foreground entry. The title therefore follows the state here: while the screen is in the foreground,
 * each new title is sent as a [SageEvent.UpdateTitle].
 */
abstract class VglsListViewModel<StateType : ListState> :
    ListViewModel<StateType>(),
    EventSink {
    protected abstract val hatchet: Hatchet
    protected abstract val dispatchers: SageDispatchers
    protected abstract val delayManager: DelayManager
    protected abstract val eventDispatcher: EventDispatcher
    protected abstract val showDebugProvider: ShowDebugProvider

    override val scheduler: SageScheduler by lazy {
        object : SageScheduler {
            override val dispatchers = this@VglsListViewModel.dispatchers
            override val coroutineScope = viewModelScope
            override val delayManager = this@VglsListViewModel.delayManager
        }
    }

    // The same dispatcher as before in production (Default); tests inject theirs through dispatchers.
    override val derivationDispatcher: CoroutineDispatcher get() = dispatchers.computation

    val showDebug by lazy { showDebugProvider.showDebugFlow }

    /** The typed state, for a screen that reads what it last showed. */
    protected val internalUiState: StateFlow<StateType> get() = state

    private val eventForwarding: Job by lazy {
        // Unconfined and UNDISPATCHED, so the collector is subscribed before the first event is emitted:
        // SAGE's buffer no longer drops events for a busy collector, but it still drops events sent
        // before anyone is collecting. Unconfined delivers on the emitting thread, which emitEvent
        // keeps on main.
        viewModelScope.launch(Dispatchers.Unconfined, start = CoroutineStart.UNDISPATCHED) {
            uiEvents.collect { event ->
                hatchet.d("Emitting event: $event")
                eventDispatcher.sendEvent(event)
            }
        }
    }

    private var titleJob: Job? = null

    protected open fun handleEvent(event: SageEvent) {}

    override fun sendAction(action: SageAction) {
        eventForwarding

        // Device back only navigates; the screen never sees it.
        if (action is SageAction.DeviceBack) {
            emitEvent(SageEvent.NavigateBack(this.javaClass.simpleName))
            return
        }

        when (action) {
            is SageAction.Resume -> onResume()
            is SageAction.Pause -> onPause()
            else -> Unit
        }

        super.sendAction(action)
    }

    override fun sendEvent(event: SageEvent) {
        val main = scheduler.dispatchers.main
        viewModelScope.launch(main) {
            handleEvent(event)
        }
    }

    // The app's EventDispatcher and its sinks are main-thread only, and the forwarder delivers on the
    // emitting thread, so every event is emitted from main. Main runs these in the order they were posted.
    override fun emitEvent(event: SageEvent) {
        eventForwarding
        viewModelScope.launch(scheduler.dispatchers.main) {
            super.emitEvent(event)
        }
    }

    override fun onCleared() {
        eventDispatcher.removeEventSink(this)
        super.onCleared()
    }

    private fun onResume() {
        if (titleJob != null) return

        eventDispatcher.addEventSink(this)
        emitEvent(SageEvent.ShowUiChrome)
        titleJob = viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            uiStateActual
                .map { it.title }
                .filter { it.title != null }
                .distinctUntilChanged()
                .collect { title ->
                    emitEvent(
                        SageEvent.UpdateTitle(
                            title = title.title,
                            subtitle = title.subtitle,
                            shouldShowBack = title.shouldShowBack,
                            source = this@VglsListViewModel.javaClass.simpleName,
                        )
                    )
                }
        }
    }

    private fun onPause() {
        eventDispatcher.removeEventSink(this)
        titleJob?.cancel()
        titleJob = null
    }

    protected fun <ListType, ReturnType> Flow<List<ListType>>.mapList(
        mapper: (ListType) -> ReturnType
    ): Flow<List<ReturnType>> = map { list -> list.map(mapper) }
}
