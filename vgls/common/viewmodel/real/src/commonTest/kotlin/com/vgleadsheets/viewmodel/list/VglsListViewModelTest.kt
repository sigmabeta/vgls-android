package com.vgleadsheets.viewmodel.list

import com.vgleadsheets.appcomm.VglsEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.appcomm.SageEvent
import net.sigmabeta.sage.coroutines.SageDispatchers
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class VglsListViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.viewModel() = TitledViewModel(
        scope = backgroundScope,
        dispatchers = SageDispatchers(dispatcher, dispatcher, dispatcher, dispatcher),
    )

    private fun TitledViewModel.chromeAndTitles() =
        bus.sent.filter { it is SageEvent.ShowUiChrome || it is SageEvent.UpdateTitle }

    private fun titles(vararg titles: String) =
        titles.map { SageEvent.UpdateTitle(title = it, source = "TitledViewModel") }

    @Test
    fun `resume shows the chrome and the title`() = runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.sendAction(SageAction.Resume)
        advanceUntilIdle()

        assertEquals(
            listOf<SageEvent>(SageEvent.ShowUiChrome) + titles("First"),
            viewModel.chromeAndTitles(),
        )
        assertEquals(listOf<Any>(viewModel), viewModel.bus.sinks)
    }

    @Test
    fun `repeated resumes do not repeat the chrome or the title`() = runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.sendAction(SageAction.Resume)
        viewModel.sendAction(SageAction.Resume)
        viewModel.sendAction(SageAction.Resume)
        advanceUntilIdle()

        assertEquals(
            listOf<SageEvent>(SageEvent.ShowUiChrome) + titles("First"),
            viewModel.chromeAndTitles(),
        )
        assertEquals(listOf<SageAction>(SageAction.Resume), viewModel.handled)
    }

    @Test
    fun `a new title is sent once while the screen stays in the foreground`() = runTest(dispatcher) {
        val viewModel = viewModel()
        viewModel.sendAction(SageAction.Resume)
        advanceUntilIdle()

        viewModel.retitle("Second")
        advanceUntilIdle()
        // The list screen sends a Resume for every new title.
        viewModel.sendAction(SageAction.Resume)
        advanceUntilIdle()

        assertEquals(
            listOf<SageEvent>(SageEvent.ShowUiChrome) + titles("First", "Second"),
            viewModel.chromeAndTitles(),
        )
    }

    @Test
    fun `a pause stops title updates and the next resume shows the screen again`() = runTest(dispatcher) {
        val viewModel = viewModel()
        viewModel.sendAction(SageAction.Resume)
        advanceUntilIdle()

        viewModel.sendAction(SageAction.Pause)
        advanceUntilIdle()
        assertTrue(viewModel.bus.sinks.isEmpty())

        viewModel.retitle("Second")
        advanceUntilIdle()
        assertEquals(listOf<SageEvent>(SageEvent.ShowUiChrome) + titles("First"), viewModel.chromeAndTitles())

        viewModel.sendAction(SageAction.Resume)
        advanceUntilIdle()

        assertEquals(
            listOf<SageEvent>(SageEvent.ShowUiChrome) + titles("First") +
                listOf<SageEvent>(SageEvent.ShowUiChrome) + titles("Second"),
            viewModel.chromeAndTitles(),
        )
        assertEquals(listOf<Any>(viewModel), viewModel.bus.sinks)
    }

    @Test
    fun `a sent event is not kept for a later collector`() = runTest(dispatcher) {
        val viewModel = viewModel()
        viewModel.sendAction(SageAction.Resume)
        advanceUntilIdle()

        viewModel.emit(VglsEvent.RefreshDb)
        advanceUntilIdle()

        assertTrue(viewModel.replayedEvents.isEmpty())
        assertEquals(1, viewModel.bus.sent.count { it == VglsEvent.RefreshDb })
    }

    @Test
    fun `a typed app event reaches the dispatcher as the same event`() = runTest(dispatcher) {
        val viewModel = viewModel()
        val event = VglsEvent.OpenUrl("https://example.com")

        viewModel.emit(event)
        advanceUntilIdle()

        assertEquals(listOf<SageEvent>(event), viewModel.bus.sent)
    }

    @Test
    fun `device back navigates back`() = runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.sendAction(SageAction.DeviceBack)
        advanceUntilIdle()

        assertEquals(
            listOf<SageEvent>(SageEvent.NavigateBack("TitledViewModel")),
            viewModel.bus.sent,
        )
    }

    @Test
    fun `device back is not handed to the screen`() = runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.sendAction(SageAction.DeviceBack)
        advanceUntilIdle()

        assertTrue(viewModel.handled.isEmpty())
    }

    @Test
    fun `a burst of events sent one after another all arrive in order`() = runTest(dispatcher) {
        val viewModel = viewModel()
        val burst: List<SageEvent> = (1..BURST_SIZE).map { VglsEvent.OpenUrl("https://example.com/$it") }

        burst.forEach { viewModel.emit(it) }
        advanceUntilIdle()

        assertEquals(burst, viewModel.bus.sent)
    }

    @Test
    fun `events sent while another is being delivered all arrive in order`() = runTest(dispatcher) {
        val viewModel = viewModel()
        val burst: List<SageEvent> = (1..BURST_SIZE).map { VglsEvent.OpenUrl("https://example.com/$it") }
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
        val viewModel = TitledViewModel(
            scope = backgroundScope,
            dispatchers = SageDispatchers(dispatcher, dispatcher, dispatcher, main),
        )
        val deliveredOnMain = mutableListOf<Boolean>()
        viewModel.bus.onSend = { deliveredOnMain += main.running }
        val event = VglsEvent.OpenUrl("https://example.com")

        launch(dispatcher) { viewModel.emit(event) }
        advanceUntilIdle()

        assertEquals(listOf<SageEvent>(event), viewModel.bus.sent)
        assertEquals(listOf(true), deliveredOnMain)
    }

    private companion object {
        const val BURST_SIZE = 50
    }
}
