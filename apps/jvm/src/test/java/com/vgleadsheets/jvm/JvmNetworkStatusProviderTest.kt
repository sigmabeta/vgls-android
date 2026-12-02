package com.vgleadsheets.jvm

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import net.sigmabeta.sage.connectivity.NetworkStatus
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.testing.RecordingHatchet
import net.sigmabeta.sage.testing.single
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class JvmNetworkStatusProviderTest {
    private var reachable = true
    private var apiUp = true
    private var apiThrows: Exception? = null
    private var probes = 0
    private val focused = MutableStateFlow(false)
    private val hatchet = RecordingHatchet()

    // Its own scheduler, advanced by hand: the provider's poll loop never goes idle, so runTest
    // (which drains its scheduler after the body) would hang.
    private val scheduler = TestCoroutineScheduler()

    private fun runCurrent() = scheduler.runCurrent()

    private fun advanceTimeBy(millis: Long) {
        scheduler.advanceTimeBy(millis)
        scheduler.runCurrent()
    }

    private fun provider() = JvmNetworkStatusProvider(
        hatchet = hatchet,
        dispatchers = SageDispatchers.single(StandardTestDispatcher(scheduler)),
        apiProbe = {
            probes++
            apiThrows?.let { throw it }
            apiUp
        },
        windowFocused = focused,
        internetReachable = { reachable },
    )

    @Test
    fun startsOnlineBeforeAnyCheckLands() {
        val provider = provider()

        assertEquals(NetworkStatus.ONLINE, provider.status.value)
    }

    @Test
    fun initialCheckProbesTheApiWhenInternetIsReachable() {
        val provider = provider()
        runCurrent()

        assertEquals(1, probes)
        assertEquals(NetworkStatus.ONLINE, provider.status.value)
    }

    @Test
    fun initialCheckDemotesWhenApiIsUnreachable() {
        apiUp = false
        val provider = provider()
        runCurrent()

        assertEquals(NetworkStatus.ONLINE_API_UNREACHABLE, provider.status.value)
    }

    @Test
    fun initialCheckGoesOfflineWithoutProbingWhenNoHostAnswers() {
        reachable = false
        val provider = provider()
        runCurrent()

        assertEquals(NetworkStatus.OFFLINE, provider.status.value)
        assertEquals(0, probes)
    }

    @Test
    fun doesNotPollWhileTheWindowIsUnfocused() {
        val provider = provider()
        runCurrent()
        reachable = false

        advanceTimeBy(60_000)

        assertEquals(NetworkStatus.ONLINE, provider.status.value)
    }

    @Test
    fun focusChecksImmediatelyThenEveryTenSeconds() {
        val provider = provider()
        runCurrent()
        reachable = false

        focused.value = true
        runCurrent()
        assertEquals(NetworkStatus.OFFLINE, provider.status.value)

        // Offline -> online is picked up by the next poll, not before.
        reachable = true
        advanceTimeBy(9_999)
        assertEquals(NetworkStatus.OFFLINE, provider.status.value)
        advanceTimeBy(1)
        runCurrent()
        assertEquals(NetworkStatus.ONLINE, provider.status.value)
    }

    @Test
    fun comingBackOnlineRunsTheApiProbeAgain() {
        reachable = false
        val provider = provider()
        runCurrent()
        focused.value = true
        runCurrent()
        assertEquals(0, probes)

        reachable = true
        advanceTimeBy(10_000)
        runCurrent()

        assertEquals(1, probes)
        assertEquals(NetworkStatus.ONLINE, provider.status.value)
    }

    @Test
    fun losingFocusStopsPolling() {
        val provider = provider()
        focused.value = true
        runCurrent()

        focused.value = false
        runCurrent()
        reachable = false
        advanceTimeBy(60_000)

        assertEquals(NetworkStatus.ONLINE, provider.status.value)
    }

    @Test
    fun pollingKeepsTheApiVerdictWhileInternetStaysUp() {
        apiUp = false
        val provider = provider()
        focused.value = true
        runCurrent()
        assertEquals(NetworkStatus.ONLINE_API_UNREACHABLE, provider.status.value)

        advanceTimeBy(30_000)
        runCurrent()

        assertEquals(NetworkStatus.ONLINE_API_UNREACHABLE, provider.status.value)
        assertEquals(1, probes)
    }

    @Test
    fun checkApiAvailabilityPromotesOnceTheApiAnswers() {
        apiUp = false
        val provider = provider()
        runCurrent()
        apiUp = true

        runBlocking { provider.checkApiAvailability() }

        assertEquals(NetworkStatus.ONLINE, provider.status.value)
    }

    @Test
    fun checkApiAvailabilityDoesNotProbeWhileOffline() {
        reachable = false
        val provider = provider()
        runCurrent()

        runBlocking { provider.checkApiAvailability() }

        assertEquals(0, probes)
        assertEquals(NetworkStatus.OFFLINE, provider.status.value)
    }

    @Test
    fun anIoErrorFromTheProbeCountsAsUnreachable() {
        apiThrows = IOException("refused")
        val provider = provider()
        runCurrent()

        assertEquals(NetworkStatus.ONLINE_API_UNREACHABLE, provider.status.value)
    }

    @Test
    fun transitionsAreLogged() {
        reachable = false
        provider()
        runCurrent()

        assertEquals(listOf("v: ONLINE -> OFFLINE"), hatchet.formatted)
    }
}
