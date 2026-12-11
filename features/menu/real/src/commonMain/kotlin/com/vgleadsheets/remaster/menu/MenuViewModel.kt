package com.vgleadsheets.remaster.menu

import androidx.lifecycle.ViewModel
import com.vgleadsheets.appcomm.VglsEvent
import com.vgleadsheets.model.SheetColorMode
import net.sigmabeta.sage.settings.ThemeMode
import com.vgleadsheets.nav.Destination
import com.vgleadsheets.offline.OfflineWorkScheduler
import com.vgleadsheets.repository.DbUpdater
import com.vgleadsheets.repository.history.SongHistoryRepository
import com.vgleadsheets.repository.history.UserContentGenerator
import com.vgleadsheets.repository.history.UserContentMigrator
import com.vgleadsheets.settings.display.SheetColorManager
import com.vgleadsheets.settings.display.SheetScrollManager
import com.vgleadsheets.settings.display.ThemeManager
import com.vgleadsheets.strings.VglsStringId
import com.vgleadsheets.viewmodel.list.VglsListViewModel
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import net.sigmabeta.sage.analytics.Analytics
import net.sigmabeta.sage.analytics.AnalyticsScreen
import net.sigmabeta.sage.appcomm.EventDispatcher
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.appcomm.SageEvent
import net.sigmabeta.sage.appinfo.AppInfo
import net.sigmabeta.sage.components.toggleExpandedDropdown
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.debug.ShowDebugProvider
import net.sigmabeta.sage.di.AppScope
import net.sigmabeta.sage.list.DelayManager
import net.sigmabeta.sage.logging.Hatchet
import net.sigmabeta.sage.settings.DebugSettingsManager
import net.sigmabeta.sage.settings.GeneralSettingsManager
import net.sigmabeta.sage.time.TimeProvider
import net.sigmabeta.sage.ui.StringProvider

@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
@ViewModelKey
@Inject
class MenuViewModel(
    override val stringProvider: StringProvider,
    override val analytics: Analytics,
    override val hatchet: Hatchet,
    override val dispatchers: SageDispatchers,
    override val delayManager: DelayManager,
    override val eventDispatcher: EventDispatcher,
    override val showDebugProvider: ShowDebugProvider,
    private val dbUpdater: DbUpdater,
    private val songHistoryRepository: SongHistoryRepository,
    private val generalSettingsManager: GeneralSettingsManager,
    private val debugSettingsManager: DebugSettingsManager,
    private val sheetColorManager: SheetColorManager,
    private val sheetScrollManager: SheetScrollManager,
    private val themeManager: ThemeManager,
    private val userContentGenerator: UserContentGenerator,
    private val userContentMigrator: UserContentMigrator,
    private val appInfo: AppInfo,
    private val threeTenTime: TimeProvider,
    private val offlineWorkScheduler: OfflineWorkScheduler,
) : VglsListViewModel<State>() {
    override val screenIdentifier = AnalyticsScreen.SETTINGS

    override fun initialState() = State()

    init {
        sendAction(SageAction.InitNoArgs)
    }

    override fun handleAction(action: SageAction) {
        when (action) {
            is SageAction.InitNoArgs -> fetchSettings()
            is SageAction.Resume -> return
            is SageAction.Noop -> return
            is Action.DropdownExpandClicked -> onDropdownExpandClicked(action.settingId)
            is Action.ThemeModeSelected -> onThemeModeSelected(action.mode)
            is Action.SheetColorModeSelected -> onSheetColorModeSelected(action.mode)
            is Action.CheckUpdatesClicked -> onCheckUpdatesClicked()
            is Action.ClearUsageClicked -> onClearUsageClicked()
            is Action.ClearSheetsClicked -> onClearSheetsClicked()
            is Action.KeepScreenOnClicked -> onKeepScreenOnClicked()
            is Action.ScrollFreelyInPortraitClicked -> onScrollFreelyInPortraitClicked()
            is Action.WebsiteLinkClicked -> onWebsiteLinkClicked()
            is Action.IgdbClicked -> onIgdbClicked()
            is Action.PrivacyLinkClicked -> onPrivacyLinkClicked()
            is Action.WhatsNewClicked -> onWhatsNewClicked()
            is Action.BuildDateClicked -> onBuildDateClicked()
            is Action.LicensesLinkClicked -> onLicensesLinkClicked()
            is Action.FakeApiClicked -> onFakeApiClicked()
            is Action.DebugDelayClicked -> onDebugDelayClicked()
            is Action.DebugShowNavSnackbarsClicked -> onDebugShowNavSnackbarsClicked()
            is Action.DebugRenderOverlayClicked -> onDebugRenderOverlayClicked()
            is Action.GenerateUserContentClicked -> onGenerateUserContentClicked()
            is Action.GenerateUserContentLegacyClicked -> onGenerateUserContentLegacyClicked()
            is Action.MigrateUserContentLegacyClicked -> onMigrateUserContentLegacyClicked()
            is Action.RestartAppClicked -> onRestartAppClicked()
            is Action.RunOfflineDownloadClicked -> onRunOfflineDownloadClicked()
            is Action.OfflineUpdatesClicked -> onOfflineUpdatesClicked()
        }
    }

    private fun onCheckUpdatesClicked() {
        offlineWorkScheduler.scheduleDownload()
        updateState { it.copy(refreshCheckStatus = LCE.Content(Unit)) }
        emitEvent(
            SageEvent.ShowSnackbar(
                stringProvider.getString(VglsStringId.SNACKBAR_UPDATE_ENQUEUED),
                false,
                source = "DebugMenu"
            )
        )
    }

    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private fun onClearUsageClicked() {
        updateState { it.copy(usageDbClearStatus = LCE.Loading("clearUsage")) }

        scheduler.coroutineScope.launch(scheduler.dispatchers.disk) {
            try {
                songHistoryRepository.clearUsage()

                updateState { it.copy(usageDbClearStatus = LCE.Content(Unit)) }
                emitEvent(
                    SageEvent.ShowSnackbar(
                        stringProvider.getString(VglsStringId.SNACKBAR_USAGE_CLEARED),
                        false,
                        source = "DebugMenu"
                    )
                )
            } catch (error: Throwable) {
                showError("An error occurred clearing usage history.")
            }
        }
    }

    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private fun onClearSheetsClicked() {
        updateState { it.copy(sheetDbClearStatus = LCE.Loading("clearSheets")) }

        scheduler.coroutineScope.launch(scheduler.dispatchers.disk) {
            try {
                dbUpdater.clearSheets()

                updateState { it.copy(sheetDbClearStatus = LCE.Content(Unit)) }
                emitEvent(
                    SageEvent.ShowSnackbar(
                        stringProvider.getString(VglsStringId.SNACKBAR_SHEETS_CLEARED),
                        false,
                        source = "DebugMenu"
                    )
                )
            } catch (error: Throwable) {
                showError("An error occurred clearing sheet database.")
            }
        }
    }

    private fun onKeepScreenOnClicked() {
        val oldValue = internalUiState.value.keepScreenOn ?: return
        generalSettingsManager.setKeepScreenOn(!oldValue)
    }

    private fun onScrollFreelyInPortraitClicked() {
        val oldValue = internalUiState.value.scrollFreelyInPortrait ?: return
        sheetScrollManager.setScrollFreelyInPortrait(!oldValue)
    }

    private fun onDropdownExpandClicked(settingId: String) {
        val current = internalUiState.value.expandedDropdownId
        updateState { it.copy(expandedDropdownId = toggleExpandedDropdown(current, settingId)) }
    }

    private fun onThemeModeSelected(mode: ThemeMode) {
        themeManager.setThemeMode(mode)
        updateState { it.copy(expandedDropdownId = null) }
    }

    private fun onSheetColorModeSelected(mode: SheetColorMode) {
        sheetColorManager.setSheetColorMode(mode)
        updateState { it.copy(expandedDropdownId = null) }
    }

    private fun onLicensesLinkClicked() {
        navigateTo(Destination.LICENSES.noArgs())
    }

    private fun onWebsiteLinkClicked() {
        emitEvent(VglsEvent.WebsiteLinkClicked)
    }

    private fun onPrivacyLinkClicked() {
        emitEvent(VglsEvent.PrivacyLinkClicked)
    }

    private fun onIgdbClicked() {
        emitEvent(VglsEvent.IgdbLinkClicked)
    }

    private fun onWhatsNewClicked() {
        navigateTo(Destination.UPDATES.noArgs())
    }

    private fun onOfflineUpdatesClicked() {
        navigateTo(Destination.OFFLINE_UPDATES.noArgs())
    }

    @Suppress("MagicNumber")
    private fun onBuildDateClicked() {
        val oldValue = internalUiState.value.debugClickCount
        val newValue = oldValue + 1
        updateState { it.copy(debugClickCount = newValue) }
        if (newValue < 5) {
            return
        }

        toggleShouldShowDebug()
    }

    private fun toggleShouldShowDebug() {
        val oldValue = internalUiState.value.shouldShowDebug ?: return
        val newValue = !oldValue
        debugSettingsManager.setShouldShowDebug(newValue)
    }

    private fun onFakeApiClicked() {
        val oldValue = internalUiState.value.debugShouldUseFakeApi ?: return
        updateState { it.copy(debugShouldUseFakeApi = null) }
        debugSettingsManager.setShouldUseFakeApi(!oldValue)
    }

    private fun onDebugDelayClicked() {
        val oldValue = internalUiState.value.debugShouldDelay ?: return
        updateState { it.copy(debugShouldDelay = null) }
        debugSettingsManager.setShouldDelay(!oldValue)
    }

    private fun onDebugShowNavSnackbarsClicked() {
        val oldValue = internalUiState.value.debugShouldShowNavSnackbars ?: return
        updateState { it.copy(debugShouldShowNavSnackbars = null) }
        debugSettingsManager.setShouldShowSnackbars(!oldValue)
    }

    private fun onDebugRenderOverlayClicked() {
        val oldValue = internalUiState.value.debugShouldShowRenderOverlay ?: return
        updateState { it.copy(debugShouldShowRenderOverlay = null) }
        debugSettingsManager.setShouldShowRenderOverlay(!oldValue)
    }

    private fun fetchSettings() {
        fetchKeepScreenOn()
        fetchThemeMode()
        fetchSheetColorMode()
        fetchScrollFreelyInPortrait()
        fetchAppInfo()
        fetchShouldShowDebug()
        fetchDebugShouldUseFakeApi()
        fetchDebugShouldDelay()
        fetchDebugShouldShowNavSnackbars()
        fetchDebugShouldShowRenderOverlay()
    }

    private fun fetchAppInfo() {
        updateState { it.copy(appInfo = null) }
        flow { emit(Unit) }
            .onEach { _ ->
                updateState {
                    it.copy(
                        appInfo = appInfo,
                        formattedBuildDate = threeTenTime.longDateTextFromMillis(appInfo.buildTimeMs ?: 0)
                    )
                }
            }
            .runInBackground()
    }

    private fun fetchKeepScreenOn() {
        updateState { it.copy(keepScreenOn = null) }
        generalSettingsManager
            .getKeepScreenOn()
            .onEach { value ->
                updateState { it.copy(keepScreenOn = value) }
            }
            .runInBackground()
    }

    private fun fetchThemeMode() {
        themeManager
            .themeModeFlow()
            .onEach { mode ->
                updateState { it.copy(themeMode = mode) }
            }
            .runInBackground()
    }

    private fun fetchSheetColorMode() {
        sheetColorManager
            .sheetColorModeFlow()
            .onEach { mode ->
                updateState { it.copy(sheetColorMode = mode) }
            }
            .runInBackground()
    }

    private fun fetchScrollFreelyInPortrait() {
        sheetScrollManager
            .scrollFreelyInPortraitFlow()
            .onEach { value ->
                updateState { it.copy(scrollFreelyInPortrait = value) }
            }
            .runInBackground()
    }

    private fun fetchShouldShowDebug() {
        updateState { it.copy(shouldShowDebug = null) }
        debugSettingsManager
            .getShouldShowDebug()
            .onEach { value ->
                updateState { it.copy(shouldShowDebug = value) }
            }
            .runInBackground()
    }

    private fun fetchDebugShouldUseFakeApi() {
        updateState { it.copy(debugShouldUseFakeApi = null) }
        debugSettingsManager
            .getShouldUseFakeApi()
            .onEach { value ->
                updateState { it.copy(debugShouldUseFakeApi = value) }
            }
            .runInBackground()
    }

    private fun fetchDebugShouldDelay() {
        updateState { it.copy(debugShouldDelay = null) }
        debugSettingsManager
            .getShouldDelay()
            .onEach { value ->
                updateState { it.copy(debugShouldDelay = value) }
            }
            .runInBackground()
    }

    private fun fetchDebugShouldShowNavSnackbars() {
        updateState { it.copy(debugShouldShowNavSnackbars = null) }
        debugSettingsManager
            .getShouldShowSnackbars()
            .onEach { value ->
                updateState { it.copy(debugShouldShowNavSnackbars = value) }
            }
            .runInBackground()
    }

    private fun fetchDebugShouldShowRenderOverlay() {
        updateState { it.copy(debugShouldShowRenderOverlay = null) }
        debugSettingsManager
            .getShouldShowRenderOverlay()
            .onEach { value ->
                updateState { it.copy(debugShouldShowRenderOverlay = value) }
            }
            .runInBackground()
    }

    private fun onGenerateUserContentClicked() {
        updateState { it.copy(songRecordsGenerated = null) }
        userContentGenerator
            .generateRandomUserData()
            .onEach { songsAdded ->
                emitEvent(
                    SageEvent.ShowSnackbar(
                        stringProvider.getStringOneInt(VglsStringId.SNACKBAR_SONGS_ADDED, songsAdded),
                        false,
                        source = "DebugMenu"
                    )
                )
                updateState { it.copy(songRecordsGenerated = songsAdded) }
            }
            .runInBackground()
    }

    private fun onGenerateUserContentLegacyClicked() {
        updateState { it.copy(songRecordsGeneratedLegacy = null) }
        userContentGenerator
            .generateRandomUserDataLegacy()
            .onEach { songsAdded ->
                emitEvent(
                    SageEvent.ShowSnackbar(
                        stringProvider.getStringOneInt(
                            VglsStringId.SNACKBAR_SONGS_ADDED_LEGACY,
                            songsAdded
                        ),
                        false,
                        source = "DebugMenu"
                    )
                )
                updateState { it.copy(songRecordsGeneratedLegacy = songsAdded) }
            }
            .runInBackground()
    }

    private fun onMigrateUserContentLegacyClicked() {
        updateState { it.copy(songRecordsMigrated = null) }
        userContentMigrator
            .migrateUserData()
            .onEach { songsAdded ->
                emitEvent(
                    SageEvent.ShowSnackbar(
                        stringProvider.getStringOneInt(
                            VglsStringId.SNACKBAR_SONGS_MIGRATED,
                            songsAdded
                        ),
                        false,
                        source = "DebugMenu"
                    )
                )
                updateState { it.copy(songRecordsMigrated = songsAdded) }
            }
            .runInBackground()
    }

    private fun showError(message: String) {
        hatchet.e("Error occurred: $message")
        emitEvent(
            SageEvent.ShowSnackbar(
                message = stringProvider.getString(VglsStringId.SNACKBAR_ERROR_GENERIC),
                withDismissAction = false,
                actionDetails = null,
                source = Destination.HOME.destName
            )
        )
    }

    private fun onRunOfflineDownloadClicked() {
        updateState { it.copy(offlineDownloadStatus = LCE.Loading("offlineDownload")) }
        offlineWorkScheduler.scheduleDownload()
        updateState { it.copy(offlineDownloadStatus = LCE.Content(Unit)) }
        emitEvent(
            SageEvent.ShowSnackbar(
                stringProvider.getString(VglsStringId.SNACKBAR_OFFLINE_DOWNLOAD_ENQUEUED),
                false,
                source = "DebugMenu"
            )
        )
    }

    private fun onRestartAppClicked() {
        emitEvent(
            VglsEvent.RestartApp
        )
    }

    private fun navigateTo(destinationString: String) {
        emitEvent(
            SageEvent.NavigateTo(
                destinationString,
                Destination.MENU.destName
            )
        )
    }
}
