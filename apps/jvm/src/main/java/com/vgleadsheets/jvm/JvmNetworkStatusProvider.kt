package com.vgleadsheets.jvm

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.sigmabeta.sage.connectivity.NetworkStatus
import net.sigmabeta.sage.connectivity.NetworkStatusProvider
import net.sigmabeta.sage.connectivity.ProbingNetworkStatusProvider
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.logging.Hatchet
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import kotlin.coroutines.CoroutineContext

/**
 * Desktop [NetworkStatusProvider]: the reachability signal over SAGE's [ProbingNetworkStatusProvider]
 * state machine (API probe on going online, demotion, re-probe on demand). The JVM has no OS
 * connectivity callbacks, so the signal is polled — but only while the window is focused
 * ([windowFocused]): on gaining focus it checks immediately, then every [POLL_INTERVAL_MS] while
 * focus is held, and stops when focus is lost. Each check "pings" a few well-known public DNS
 * resolvers — a TCP connect to port 53, since real ICMP needs root on the JVM
 * (`InetAddress.isReachable` silently falls back to TCP port 7, which these hosts don't answer).
 * Any host reachable → internet is up; none → [NetworkStatus.OFFLINE]. There's no desktop analog of
 * [NetworkStatus.ONLINE_NO_INTERNET] (a captive portal just reads as OFFLINE).
 *
 * Optimistic until the first check lands: nothing retries a request the offline fail-fast plugin
 * rejects, so a pessimistic OFFLINE start would fail startup requests (update check, sheet loads).
 * Starting ONLINE just means those behave as a plain network call would if we are in fact offline.
 * (Android starts OFFLINE.)
 */
class JvmNetworkStatusProvider(
    hatchet: Hatchet,
    dispatchers: SageDispatchers,
    apiProbe: suspend () -> Boolean,
    private val windowFocused: StateFlow<Boolean>,
    hosts: List<String> = DEFAULT_HOSTS,
    private val internetReachable: suspend () -> Boolean = { anyHostReachable(hosts, dispatchers.network) },
) : ProbingNetworkStatusProvider(
    initial = NetworkStatus.ONLINE,
    hatchet = hatchet,
    scope = CoroutineScope(SupervisorJob() + dispatchers.network),
    apiProbe = apiProbe,
    isProbeFailure = { it is IOException },
) {
    private val pollScope = CoroutineScope(SupervisorJob() + dispatchers.network)

    init {
        // Initial check, off the calling thread (this is constructed lazily, often on the UI thread).
        // The status already reads ONLINE, so a reachable result wouldn't transition — probe the API
        // explicitly instead.
        pollScope.launch {
            if (internetReachable()) launchProbe() else setStatus(NetworkStatus.OFFLINE)
        }

        pollScope.launch {
            // collectLatest cancels the running poll loop as soon as focus is lost.
            windowFocused.collectLatest { focused ->
                if (!focused) return@collectLatest
                while (true) {
                    updateStatus(internetReachable())
                    delay(POLL_INTERVAL_MS)
                }
            }
        }
    }

    private fun updateStatus(reachable: Boolean) {
        when {
            !reachable -> setStatus(NetworkStatus.OFFLINE)

            // Already online (or online with the API down): keep the API verdict until re-probed.
            status.value == NetworkStatus.OFFLINE -> setStatus(NetworkStatus.ONLINE)
        }
    }

    private companion object {
        val DEFAULT_HOSTS = listOf("1.1.1.1", "8.8.8.8", "9.9.9.9")
        const val DNS_PORT = 53
        const val CONNECT_TIMEOUT_MS = 1_500
        const val POLL_INTERVAL_MS = 10_000L

        suspend fun anyHostReachable(hosts: List<String>, context: CoroutineContext): Boolean = coroutineScope {
            hosts.map { host -> async { isReachable(host, context) } }.awaitAll().any { it }
        }

        suspend fun isReachable(host: String, context: CoroutineContext): Boolean = withContext(context) {
            try {
                Socket().use { it.connect(InetSocketAddress(host, DNS_PORT), CONNECT_TIMEOUT_MS) }
                true
            } catch (_: IOException) {
                // Expected every poll while offline; the resulting status transition is what gets logged.
                false
            }
        }
    }
}
