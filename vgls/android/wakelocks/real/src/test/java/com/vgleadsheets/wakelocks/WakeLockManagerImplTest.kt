package com.vgleadsheets.wakelocks

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import net.sigmabeta.sage.appcomm.EventDispatcher
import net.sigmabeta.sage.appcomm.EventSink
import net.sigmabeta.sage.appcomm.SageEvent
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.testing.FakeStringProvider
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class WakeLockManagerImplTest {
    private val background = StandardTestDispatcher()
    private val main = FlaggingDispatcher(background)
    private val sink = MainRecordingEventDispatcher(main)

    private fun TestScope.manager() = WakeLockManagerImpl(
        eventDispatcher = sink,
        coroutineScope = backgroundScope,
        dispatchers = SageDispatchers(background, background, background, main),
        stringProvider = FakeStringProvider.ids(),
    )

    @Test
    fun `the timer's events reach the sink on main, ten minutes apart`() = runTest(background) {
        val manager = manager()

        launch(background) { manager.keepScreenOn() }
        runCurrent()
        assertEquals(listOf<SageEvent>(SageEvent.ScreenOnTimerStarted), sink.sent)

        advanceTimeBy(WakeLockManagerImpl.DURATION_SCREEN_ON - 1.milliseconds)
        runCurrent()
        assertEquals(listOf<SageEvent>(SageEvent.ScreenOnTimerStarted), sink.sent)

        advanceTimeBy(2.milliseconds)
        runCurrent()
        assertEquals(3, sink.sent.size, "sent: ${sink.sent}")
        assertEquals(SageEvent.ScreenOnTimerEnded(reason = "Expired"), sink.sent[1])
        assertIs<SageEvent.ShowSnackbar>(sink.sent[2])
        assertEquals(listOf(true, true, true), sink.onMain)
    }

    @Test
    fun `allowing the screen off from a background thread reaches the sink on main`() = runTest(background) {
        val manager = manager()

        launch(background) { manager.allowScreenOff() }
        runCurrent()

        assertEquals(listOf<SageEvent>(SageEvent.ScreenOnTimerEnded(reason = "Disabled")), sink.sent)
        assertEquals(listOf(true), sink.onMain)
    }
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

/** Records each event sent and whether it arrived on [main]. */
private class MainRecordingEventDispatcher(private val main: FlaggingDispatcher) : EventDispatcher {
    val sent = mutableListOf<SageEvent>()
    val onMain = mutableListOf<Boolean>()

    override val sendEvent: (SageEvent) -> Unit = {
        sent += it
        onMain += main.running
    }

    override fun addEventSink(sink: EventSink) = Unit

    override fun removeEventSink(sink: EventSink) = Unit
}
