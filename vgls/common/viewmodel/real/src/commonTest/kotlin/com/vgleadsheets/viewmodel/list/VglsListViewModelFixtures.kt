package com.vgleadsheets.viewmodel.list

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.flow.SharedFlow
import net.sigmabeta.sage.analytics.AnalyticsScreen
import net.sigmabeta.sage.analytics.AnalyticsScreenId
import net.sigmabeta.sage.appcomm.EventDispatcher
import net.sigmabeta.sage.appcomm.EventSink
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.appcomm.SageEvent
import net.sigmabeta.sage.components.ListModel
import net.sigmabeta.sage.components.TitleBarModel
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.debug.ShowDebugProvider
import net.sigmabeta.sage.list.DelayManager
import net.sigmabeta.sage.list.ListState
import net.sigmabeta.sage.logging.Hatchet
import net.sigmabeta.sage.settings.DebugSettingsManager
import net.sigmabeta.sage.testing.FakeAnalytics
import net.sigmabeta.sage.testing.FakeStorage
import net.sigmabeta.sage.testing.FakeStringProvider
import net.sigmabeta.sage.testing.RecordingHatchet
import net.sigmabeta.sage.ui.StringProvider
import kotlin.coroutines.CoroutineContext

/** A state whose only content is its title. */
data class TitledState(val title: String? = null) : ListState() {
    override fun title(stringProvider: StringProvider) = TitleBarModel(title = title)

    override fun toListItems(stringProvider: StringProvider): List<ListModel> = emptyList()
}

/** Runs each block on [delegate] and tells whether a block of its own is running right now. */
class FlaggingDispatcher(private val delegate: CoroutineDispatcher) : CoroutineDispatcher() {
    var running = false
        private set

    override fun dispatch(context: CoroutineContext, block: Runnable) {
        delegate.dispatch(context) {
            running = true
            try {
                block.run()
            } finally {
                running = false
            }
        }
    }
}

/** An [EventDispatcher] that records what was sent and who is registered. */
class RecordingEventDispatcher : EventDispatcher {
    val sent = mutableListOf<SageEvent>()
    val sinks = mutableListOf<EventSink>()

    /** Runs for each event after it is recorded, the way a real sink may react by sending more. */
    var onSend: (SageEvent) -> Unit = {}

    override val sendEvent: (SageEvent) -> Unit = {
        sent += it
        onSend(it)
    }

    override fun addEventSink(sink: EventSink) {
        if (sink !in sinks) sinks += sink
    }

    override fun removeEventSink(sink: EventSink) {
        sinks -= sink
    }
}

class TitledViewModel(
    scope: CoroutineScope,
    dispatchers: SageDispatchers,
    val bus: RecordingEventDispatcher = RecordingEventDispatcher(),
) : VglsListViewModel<TitledState>() {
    override val eventDispatcher: EventDispatcher = bus
    override val derivationDispatcher: CoroutineDispatcher = dispatchers.computation
    override val stringProvider: StringProvider = FakeStringProvider.ids()
    override val hatchet: Hatchet = RecordingHatchet()
    override val analytics = FakeAnalytics()
    override val dispatchers: SageDispatchers = dispatchers
    override val delayManager = object : DelayManager {
        override fun shouldDelay() = false
    }
    override val showDebugProvider = ShowDebugProvider(DebugSettingsManager(FakeStorage()), scope, dispatchers)
    override val screenIdentifier: AnalyticsScreenId? = AnalyticsScreen.SEARCH

    val handled = mutableListOf<SageAction>()

    override fun initialState() = TitledState(title = "First")

    override fun handleAction(action: SageAction) {
        handled += action
    }

    fun retitle(title: String) = updateState { it.copy(title = title) }

    fun emit(event: SageEvent) = emitEvent(event)

    val replayedEvents: List<SageEvent> get() = uiEvents.replayCache
}
