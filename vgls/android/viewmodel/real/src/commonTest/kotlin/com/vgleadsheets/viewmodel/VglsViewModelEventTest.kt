package com.vgleadsheets.viewmodel

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import net.sigmabeta.sage.analytics.AnalyticsScreenId
import net.sigmabeta.sage.appcomm.EventDispatcher
import net.sigmabeta.sage.appcomm.EventSink
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.appcomm.SageEvent
import net.sigmabeta.sage.appcomm.SageState
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.debug.ShowDebugProvider
import net.sigmabeta.sage.list.DelayManager
import net.sigmabeta.sage.logging.Hatchet
import net.sigmabeta.sage.settings.DebugSettingsManager
import net.sigmabeta.sage.testing.FakeAnalytics
import net.sigmabeta.sage.testing.FakeStorage
import net.sigmabeta.sage.testing.RecordingHatchet
import kotlin.coroutines.CoroutineContext
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class VglsViewModelEventTest {
    private val dispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.viewModel(main: CoroutineDispatcher = dispatcher) = EmittingViewModel(
        scope = backgroundScope,
        dispatchers = SageDispatchers(dispatcher, dispatcher, dispatcher, main),
    )

    private fun titles(count: Int): List<SageEvent> =
        (1..count).map { SageEvent.UpdateTitle(title = "Title $it", source = "test") }

    @Test
    fun `a collector that subscribes after an event was delivered does not get it again`() = runTest(dispatcher) {
        val viewModel = viewModel()
        viewModel.emit(SageEvent.ShowUiChrome)
        advanceUntilIdle()

        val late = mutableListOf<SageEvent>()
        val lateJob = launch { viewModel.events.collect { late += it } }
        advanceUntilIdle()
        lateJob.cancel()

        assertEquals(listOf<SageEvent>(SageEvent.ShowUiChrome), viewModel.bus.sent)
        assertTrue(late.isEmpty(), "replayed to a late collector: $late")
    }

    @Test
    fun `events sent while another is being delivered all arrive in order`() = runTest(dispatcher) {
        val viewModel = viewModel()
        val burst = titles(BURST_SIZE)
        viewModel.bus.onSend = { event ->
            if (event == burst.first()) burst.drop(1).forEach { viewModel.emit(it) }
        }

        viewModel.emit(burst.first())
        advanceUntilIdle()

        assertEquals(burst, viewModel.bus.sent)
    }

    @Test
    fun `an event emitted from a background dispatcher reaches the dispatcher on main`() = runTest(dispatcher) {
        val main = FlaggingDispatcher(dispatcher)
        val viewModel = viewModel(main)
        val deliveredOnMain = mutableListOf<Boolean>()
        viewModel.bus.onSend = { deliveredOnMain += main.running }
        val event = SageEvent.ShowUiChrome

        launch(dispatcher) { viewModel.emit(event) }
        advanceUntilIdle()

        assertEquals(listOf<SageEvent>(event), viewModel.bus.sent)
        assertEquals(listOf(true), deliveredOnMain)
    }

    private companion object {
        const val BURST_SIZE = 50
    }
}

private object NoState : SageState

private class EmittingViewModel(
    scope: CoroutineScope,
    override val dispatchers: SageDispatchers,
    val bus: RecordingEventDispatcher = RecordingEventDispatcher(),
) : VglsViewModel<NoState>() {
    override val hatchet: Hatchet = RecordingHatchet()
    override val analytics = FakeAnalytics()
    override val delayManager = object : DelayManager {
        override fun shouldDelay() = false
    }
    override val eventDispatcher: EventDispatcher = bus
    override val showDebugProvider = ShowDebugProvider(DebugSettingsManager(FakeStorage()), scope, dispatchers)
    override val screenIdentifier: AnalyticsScreenId? = null

    override fun initialState() = NoState

    override fun handleAction(action: SageAction) = Unit

    override fun handleEvent(event: SageEvent) = Unit

    override fun sendInitAction() = Unit

    fun emit(event: SageEvent) = emitEvent(event)

    val events: SharedFlow<SageEvent> get() = internalUiEvents
}

/** Runs each block on [delegate] and tells whether a block of its own is running right now. */
private class FlaggingDispatcher(private val delegate: CoroutineDispatcher) : CoroutineDispatcher() {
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

/** An [EventDispatcher] that records what was sent. */
private class RecordingEventDispatcher : EventDispatcher {
    val sent = mutableListOf<SageEvent>()

    /** Runs for each event after it is recorded, the way a real sink may react by sending more. */
    var onSend: (SageEvent) -> Unit = {}

    override val sendEvent: (SageEvent) -> Unit = {
        sent += it
        onSend(it)
    }

    override fun addEventSink(sink: EventSink) = Unit

    override fun removeEventSink(sink: EventSink) = Unit
}
