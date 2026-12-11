package com.vgleadsheets.repository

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
import com.vgleadsheets.network.VglsApi
import com.vgleadsheets.testing.stub
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.testing.RecordingHatchet
import net.sigmabeta.sage.time.TimeProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

@OptIn(ExperimentalCoroutinesApi::class)
class DbUpdaterTest {
    private val dispatcher = StandardTestDispatcher()

    private fun dbUpdater(digest: () -> Nothing): DbUpdater {
        val dispatchers = SageDispatchers(dispatcher, dispatcher, dispatcher, dispatcher)
        val unused: (String) -> Any? = { error("unexpected call to $it") }
        val noRows: (String) -> Any? = { flowOf(emptyList<Nothing>()) }
        return DbUpdater(
            vglsApi = stub<VglsApi>("getDigest" to { digest() }, fallback = unused),
            transactionRunner = stub<TransactionRunner>(fallback = unused),
            threeTen = stub<TimeProvider>(fallback = unused),
            dispatchers = dispatchers,
            hatchet = RecordingHatchet(),
            composerAliasDataSource = stub<ComposerAliasDataSource>(fallback = unused),
            composerDataSource = stub<ComposerDataSource>("getAll" to { noRows("getAll") }, fallback = unused),
            gameAliasDataSource = stub<GameAliasDataSource>(fallback = unused),
            gameDataSource = stub<GameDataSource>("getAll" to { noRows("getAll") }, fallback = unused),
            songDataSource = stub<SongDataSource>("getAll" to { noRows("getAll") }, fallback = unused),
            songAliasDataSource = stub<SongAliasDataSource>(fallback = unused),
            tagKeyDataSource = stub<TagKeyDataSource>(fallback = unused),
            tagValueDataSource = stub<TagValueDataSource>(fallback = unused),
            dbStatisticsDataSource = stub<DbStatisticsDataSource>(fallback = unused),
            sheetDownloader = stub<SheetDownloader>(fallback = unused),
        )
    }

    @Test
    fun `a failure fetching the digest aborts the update`() = runTest(dispatcher) {
        val updater = dbUpdater { throw IllegalStateException("offline") }

        assertEquals(listOf(false), updater.refresh().toList())
    }

    @Test
    fun `a cancellation while fetching the digest is not reported as a failed update`() = runTest(dispatcher) {
        val updater = dbUpdater { throw CancellationException("scope closed") }

        assertFailsWith<CancellationException> { updater.refresh().toList() }
    }
}
