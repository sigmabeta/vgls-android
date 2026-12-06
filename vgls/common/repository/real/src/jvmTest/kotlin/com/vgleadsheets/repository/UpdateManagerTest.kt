package com.vgleadsheets.repository

import com.vgleadsheets.appcomm.ActionDeserializer
import com.vgleadsheets.database.TransactionRunner
import com.vgleadsheets.database.dao.ComposerAliasDataSource
import com.vgleadsheets.database.dao.ComposerDataSource
import com.vgleadsheets.database.dao.DbStatisticsDataSource
import com.vgleadsheets.database.dao.GameAliasDataSource
import com.vgleadsheets.database.dao.GameDataSource
import com.vgleadsheets.database.dao.SongAliasDataSource
import com.vgleadsheets.database.dao.SongDataSource
import com.vgleadsheets.database.dao.TagKeyDataSource
import com.vgleadsheets.database.dao.TagValueDataSource
import com.vgleadsheets.downloader.SheetDownloader
import com.vgleadsheets.model.time.Time
import com.vgleadsheets.network.VglsApi
import com.vgleadsheets.network.VgmMetadataApi
import com.vgleadsheets.network.model.ApiDigest
import com.vgleadsheets.network.model.ApiTime
import com.vgleadsheets.notif.createNotifManager
import com.vgleadsheets.testing.stub
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.testing.FakeStorage
import net.sigmabeta.sage.testing.FakeStringProvider
import net.sigmabeta.sage.testing.RecordingHatchet
import net.sigmabeta.sage.time.TimeProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class UpdateManagerTest {
    private val dispatcher = StandardTestDispatcher()
    private val dispatchers = SageDispatchers(dispatcher, dispatcher, dispatcher, dispatcher)
    private val hatchet = RecordingHatchet()
    private val scope = CoroutineScope(dispatcher + Job())
    private val statistics = FakeStatistics(scope)
    private val transactions = GatedTransactionRunner()
    private val storage = FakeStorage()

    private val unused: (String) -> Any? = { error("unexpected call to $it") }
    private val noOp: (String) -> Any? = { }
    private val noRows: (Array<Any?>) -> Any? = { flowOf(emptyList<Nothing>()) }

    private val vglsApi = stub<VglsApi>(
        "getLastUpdateTime" to { ApiTime("2020-01-01T00:00:00Z") },
        "getDigest" to { ApiDigest(composers = emptyList(), games = emptyList()) },
        fallback = unused,
    )
    private val timeProvider = stub<TimeProvider>("now" to { Instant.parse("2026-01-01T00:00:00Z") }, fallback = unused)
    private val metadataApi = stub<VgmMetadataApi>(fallback = unused)
    private val gameDataSource = stub<GameDataSource>("getAll" to noRows, "hasIgdbImage" to { false }, fallback = noOp)
    private val composerDataSource =
        stub<ComposerDataSource>("getAll" to noRows, "hasMetadataPhoto" to { false }, fallback = noOp)

    /**
     * Statistics in memory. Like Room, a write lands at once but observers hear about it a moment
     * later, so each [getTime] flow re-emits (with the same value) after it was already read.
     */
    private class FakeStatistics(private val scope: CoroutineScope) : DbStatisticsDataSource {
        private val rows = mutableMapOf<Int, Time>()
        private val invalidations = MutableStateFlow(0)

        override fun getTime(tableId: Int): Flow<Time> = invalidations.map { rows[tableId] ?: Time(tableId, 0) }

        override suspend fun insert(dbStatistics: Time) {
            rows[dbStatistics.id] = dbStatistics
            invalidate()
        }

        override suspend fun nukeTable() {
            rows.clear()
            invalidate()
        }

        private fun invalidate() {
            scope.launch {
                delay(INVALIDATION_LATENCY_MS)
                invalidations.update { it + 1 }
            }
        }
    }

    /** Counts transactions, and holds each one at [gate] so a refresh is still in flight meanwhile. */
    private class GatedTransactionRunner : TransactionRunner {
        val gate = CompletableDeferred<Unit>()
        var count = 0

        override suspend fun inTransaction(action: suspend () -> Unit) {
            count++
            gate.await()
            action()
        }
    }

    @Test
    fun `a first startup updates the catalogue exactly once`() = runTest(dispatcher) {
        updateManager()

        advanceUntilIdle()
        transactions.gate.complete(Unit)
        advanceUntilIdle()
        scope.cancel()

        assertEquals(1, transactions.count, hatchet.formatted.joinToString("\n"))
    }

    private fun updateManager() = UpdateManager(
        vglsApi = vglsApi,
        dbUpdater = dbUpdater(),
        dbStatisticsDataSource = statistics,
        threeTen = timeProvider,
        actionDeserializer = ActionDeserializer(hatchet),
        hatchet = hatchet,
        dispatchers = dispatchers,
        coroutineScope = scope,
        notifManager = createNotifManager(storage, scope, hatchet),
        stringProvider = FakeStringProvider.ids(),
        igdbCoverUpdater = IgdbCoverUpdater(metadataApi, gameDataSource, transactions, storage, hatchet),
        composerPhotoUpdater = ComposerPhotoUpdater(metadataApi, composerDataSource, transactions, storage, hatchet),
    )

    private fun dbUpdater() = DbUpdater(
        vglsApi = vglsApi,
        transactionRunner = transactions,
        threeTen = timeProvider,
        dispatchers = dispatchers,
        hatchet = hatchet,
        composerAliasDataSource = stub<ComposerAliasDataSource>(fallback = noOp),
        composerDataSource = composerDataSource,
        gameAliasDataSource = stub<GameAliasDataSource>(fallback = noOp),
        gameDataSource = gameDataSource,
        songDataSource = stub<SongDataSource>("getAll" to noRows, fallback = noOp),
        songAliasDataSource = stub<SongAliasDataSource>(fallback = noOp),
        tagKeyDataSource = stub<TagKeyDataSource>(fallback = noOp),
        tagValueDataSource = stub<TagValueDataSource>(fallback = noOp),
        dbStatisticsDataSource = statistics,
        sheetDownloader = stub<SheetDownloader>(fallback = unused),
    )

    private companion object {
        const val INVALIDATION_LATENCY_MS = 10L
    }
}
