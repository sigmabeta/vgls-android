package com.vgleadsheets.repository

import com.vgleadsheets.appcomm.ActionDeserializer
import com.vgleadsheets.appcomm.VglsAction
import com.vgleadsheets.database.dao.DbStatisticsDataSource
import com.vgleadsheets.model.time.Time
import com.vgleadsheets.model.time.TimeType
import com.vgleadsheets.network.VglsApi
import com.vgleadsheets.notif.Notif
import com.vgleadsheets.notif.NotifCategory
import com.vgleadsheets.notif.NotifManager
import com.vgleadsheets.strings.VglsStringId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import net.sigmabeta.sage.connectivity.NetworkStatus
import net.sigmabeta.sage.connectivity.NetworkUnavailableException
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.logging.Hatchet
import net.sigmabeta.sage.time.TimeProvider
import net.sigmabeta.sage.ui.StringProvider
import kotlin.time.Instant
import kotlin.time.DurationUnit
import kotlin.time.toDuration

class UpdateManager(
    private val vglsApi: VglsApi,
    private val dbUpdater: DbUpdater,
    private val dbStatisticsDataSource: DbStatisticsDataSource,
    private val threeTen: TimeProvider,
    private val actionDeserializer: ActionDeserializer,
    private val hatchet: Hatchet,
    private val dispatchers: SageDispatchers,
    private val coroutineScope: CoroutineScope,
    private val notifManager: NotifManager,
    private val stringProvider: StringProvider,
    private val igdbCoverUpdater: IgdbCoverUpdater,
    private val composerPhotoUpdater: ComposerPhotoUpdater,
) {
    init {
        setupApiUpdateTimeCheckFlow()
        // Pull cover art and composer photos once at startup, independent of the 4-hour VGLS check:
        // those are what the ETag can wrongly skip after the art tables were cleared, and the VGLS
        // gate would otherwise leave the app with no art for hours. The updaters fetch only when
        // they have nothing, so this is a cheap 304 in the normal case.
        launchCoverAndPhotoRefresh(force = false)
    }

    @Suppress("TooGenericExceptionCaught")
    fun refresh() {
        coroutineScope.launch(dispatchers.disk) {
            hatchet.v("Launching refresh attempt...")
            val lastAppCheckTime = Time(TimeType.LAST_APP_CHECK.ordinal, 0)
            dbStatisticsDataSource.insert(lastAppCheckTime)
        }
    }

    fun getLastApiUpdateTime(): Flow<Time> = getLastApiUpdateTimeInternal()

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun setupApiUpdateTimeCheckFlow() {
        getLastCheckTime()
            .map { checkLastUpdateTimeIsOldEnough(it) }
            .filter { it }
            .onEach { refreshLastApiUpdateTime() }
            .onEach { launchCoverAndPhotoRefresh(force = false) }
            // The check re-runs when this manager's own statistics write lands, and answers the same
            // "update needed" again. Restarting on that answer cancels the update it already started
            // and reads the catalogue before the first one has written it, so the second run
            // re-inserts every row. A fresh outer check (a retry) still starts a fresh dedupe.
            .flatMapLatest { dbUpdateTimeCheckFlow().distinctUntilChanged() }
            .filter { it }
            .flatMapLatest { refreshInternal() }
            .filter { it }
            .onEach { launchCoverAndPhotoRefresh(force = true) }
            .onEach { onUpdateSuccess() }
            .onCompletion { hatchet.e("Cancelled update flow because of ${it?.message}") }
            .flowOn(dispatchers.disk)
            .launchIn(coroutineScope)
    }

    private fun checkLastUpdateTimeIsOldEnough(lastCheckTime: Time): Boolean {
        if (lastCheckTime.timeMs == 0L) {
            hatchet.i("Forcing API refresh.")
            return true
        }

        val currentTime = threeTen.now().toEpochMilliseconds()
        val lastCheckAgeMillis = currentTime - lastCheckTime.timeMs
        val lastCheckAge = lastCheckAgeMillis.toDuration(DurationUnit.MILLISECONDS)

        hatchet.d("Last time we checked VGLS for updates was $lastCheckAge ago.")

        return lastCheckAge > AGE_THRESHOLD
    }

    @Suppress("ReturnCount")
    suspend fun refreshAndAwait(): Boolean {
        if (!refreshLastApiUpdateTime()) return false
        val needsUpdate = dbUpdateTimeCheckFlow().first()
        if (!needsUpdate) {
            igdbCoverUpdater.refresh(force = false)
            composerPhotoUpdater.refresh(force = false)
            return true
        }
        val updated = refreshInternal().first()
        if (updated) {
            igdbCoverUpdater.refresh(force = true)
            composerPhotoUpdater.refresh(force = true)
        }
        return updated
    }

    /**
     * Pulls the IGDB covers and composer photos in the background. [force] after a table was
     * rewritten, since rows the VGLS update added have no art even if the mappings are unchanged.
     */
    private fun launchCoverAndPhotoRefresh(force: Boolean) {
        coroutineScope.launch(dispatchers.network) {
            igdbCoverUpdater.refresh(force)
            composerPhotoUpdater.refresh(force)
        }
    }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun refreshLastApiUpdateTime(): Boolean {
        hatchet.i("Requesting API update time check...")

        val lastUpdate = try {
            vglsApi.getLastUpdateTime()
        } catch (ex: Exception) {
            emitApiUpdateErrors(ex)
            return false
        }

        val lastUpdateInstant = Instant.parse(lastUpdate.last_updated)
        val lastUpdateTime = Time(
            TimeType.LAST_VGLS_UPDATE.ordinal,
            lastUpdateInstant.toEpochMilliseconds()
        )

        val lastAppCheckTime = Time(
            TimeType.LAST_APP_CHECK.ordinal,
            threeTen.now().toEpochMilliseconds()
        )

        hatchet.d("VGLS was last updated at $lastUpdateInstant")

        dbStatisticsDataSource.insert(lastUpdateTime)
        dbStatisticsDataSource.insert(lastAppCheckTime)
        return true
    }

    private fun dbUpdateTimeCheckFlow() = combine(
        getLastDbUpdateTimeInternal(),
        getLastApiUpdateTimeInternal(),
    ) { lastDbUpdateTime, lastApiUpdateTime ->
        if (lastDbUpdateTime.timeMs == 0L) {
            hatchet.i("DB has never been updated.")
            return@combine true
        }
        val updateDiffMillis = lastApiUpdateTime.timeMs - lastDbUpdateTime.timeMs
        val updateDiff = updateDiffMillis.toDuration(DurationUnit.MILLISECONDS)

        if (updateDiffMillis <= 0) {
            hatchet.d("DB data is ${-updateDiff} newer than server data.")
            return@combine false
        }
        hatchet.d("DB data is $updateDiff older than server data.")
        true
    }

    private fun refreshInternal(): Flow<Boolean> {
        hatchet.i("Requesting DB update...")
        return dbUpdater.refresh()
            .catch { ex ->
                emitDbUpdateErrors(ex)
                emit(false)
            }
    }

    private fun emitDbUpdateErrors(ex: Throwable) {
        hatchet.e("DB update failed: ${ex.message}")
        ex.printStackTrace()
        onUpdateFailed(
            describeFailure(
                VglsStringId.ERROR_UPDATE_DB_PREFIX,
                ex,
                VglsStringId.ERROR_UPDATE_DB_REASON_GENERIC,
            ),
        )
    }

    private fun emitApiUpdateErrors(ex: Throwable) {
        hatchet.e("Last update API call failed: ${ex.message}")
        ex.printStackTrace()
        onLastUpdateCheckFailed(
            describeFailure(
                VglsStringId.ERROR_UPDATE_API_PREFIX,
                ex,
                VglsStringId.ERROR_UPDATE_REASON_GENERIC
            )
        )
    }

    private fun describeFailure(prefixId: VglsStringId, ex: Throwable, genericFallbackId: VglsStringId): String {
        val networkStatus = (ex as? NetworkUnavailableException)?.networkStatus
        val reason = when (networkStatus) {
            NetworkStatus.OFFLINE ->
                stringProvider.getString(VglsStringId.ERROR_UPDATE_REASON_OFFLINE)

            NetworkStatus.ONLINE_NO_INTERNET ->
                stringProvider.getString(VglsStringId.ERROR_UPDATE_REASON_NO_INTERNET)

            NetworkStatus.ONLINE_API_UNREACHABLE ->
                stringProvider.getString(VglsStringId.ERROR_UPDATE_REASON_API_UNREACHABLE)

            NetworkStatus.ONLINE, null ->
                stringProvider.getString(genericFallbackId)
        }
        return stringProvider.getStringTwoArgs(
            VglsStringId.ERROR_UPDATE_DESCRIPTION_FORMAT,
            stringProvider.getString(prefixId),
            reason,
        )
    }

    private fun onUpdateSuccess() {
        val title = VglsStringId.NOTIF_TITLE_DB_UPDATE_SUCCESS
        notifManager.addNotif(
            Notif(
                id = title.hashCode().toLong(),
                title = title,
                description = "VGLS has been updated and there are new sheets ready to play!",
                actionLabel = "See what's new",
                category = NotifCategory.VGLS_UPDATE,
                isOneTime = true,
                action = actionDeserializer.serializeAction(VglsAction.DbSeeWhatsNewClicked),
            )
        )
    }

    private fun onLastUpdateCheckFailed(description: String) {
        val title = VglsStringId.ERROR_API_UPDATE
        notifManager.addNotif(
            Notif(
                id = title.hashCode().toLong(),
                title = title,
                description = description,
                actionLabel = "Try again",
                category = NotifCategory.ERROR,
                isOneTime = true,
                action = actionDeserializer.serializeAction(VglsAction.RefreshDbClicked),
            )
        )
    }

    private fun onUpdateFailed(description: String) {
        val title = VglsStringId.ERROR_DB_UPDATE
        notifManager.addNotif(
            Notif(
                id = title.hashCode().toLong(),
                title = title,
                description = description,
                actionLabel = "Try again",
                category = NotifCategory.ERROR,
                isOneTime = true,
                action = actionDeserializer.serializeAction(VglsAction.RefreshDbClicked),
            )
        )
    }

    private fun getLastCheckTime() = dbStatisticsDataSource
        .getTime(TimeType.LAST_APP_CHECK.ordinal)

    private fun getLastDbUpdateTimeInternal() = dbStatisticsDataSource
        .getTime(TimeType.LAST_DB_UPDATE.ordinal)

    private fun getLastApiUpdateTimeInternal() = dbStatisticsDataSource
        .getTime(TimeType.LAST_VGLS_UPDATE.ordinal)

    companion object {
        val AGE_THRESHOLD = 4.toDuration(DurationUnit.HOURS)
    }
}
