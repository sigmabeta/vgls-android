package com.vgleadsheets.jvm.di

import com.vgleadsheets.remaster.home.ArrivalHomeSectionOrder
import com.vgleadsheets.remaster.home.HomeSectionOrder
import com.vgleadsheets.remaster.home.RandomProvider
import com.vgleadsheets.remaster.home.SystemRandomProvider
import com.vgleadsheets.appcomm.ActionDeserializer
import com.vgleadsheets.dispatchers.DelayManagerImpl
import com.vgleadsheets.environment.Environment
import com.vgleadsheets.jvm.DataDirMigration
import com.vgleadsheets.jvm.DesktopBuildInfo
import com.vgleadsheets.notif.NotifManager
import com.vgleadsheets.notif.createNotifManager
import com.vgleadsheets.repository.UpdateManager
import com.vgleadsheets.settings.display.SheetColorManager
import com.vgleadsheets.settings.display.SheetScrollManager
import com.vgleadsheets.settings.display.ThemeManager
import com.vgleadsheets.settings.part.SelectedPartManager
import com.vgleadsheets.strings.loadVglsStrings
import com.vgleadsheets.urlinfo.UrlInfoProvider
import com.vgleadsheets.versions.AppVersionManager
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Named
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.runBlocking
import net.sigmabeta.sage.analytics.Analytics
import net.sigmabeta.sage.appcomm.EventDispatcher
import net.sigmabeta.sage.appdirs.appDataDir
import net.sigmabeta.sage.appinfo.AppInfo
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.debug.RenderOverlayProvider
import net.sigmabeta.sage.debug.ShowDebugProvider
import net.sigmabeta.sage.di.AppScope
import net.sigmabeta.sage.events.EventDispatcherReal
import net.sigmabeta.sage.list.DelayManager
import net.sigmabeta.sage.logging.Hatchet
import net.sigmabeta.sage.logging.JvmHatchet
import net.sigmabeta.sage.settings.DebugSettingsManager
import net.sigmabeta.sage.settings.GeneralSettingsManager
import net.sigmabeta.sage.settings.environment.EnvironmentManager
import net.sigmabeta.sage.storage.common.PropertiesFileStorage
import net.sigmabeta.sage.storage.common.Storage
import net.sigmabeta.sage.time.JavaTimeProvider
import net.sigmabeta.sage.time.TimeProvider
import net.sigmabeta.sage.ui.MapStringProvider
import net.sigmabeta.sage.ui.StringProvider
import java.io.File

/**
 * JVM/desktop platform bindings — the analog of the Android app's platform modules (coroutines,
 * connectivity, storage, logging) plus the app-level providers from AppModule. All AppScope.
 */
@BindingContainer
@ContributesTo(AppScope::class)
object JvmPlatformModule {
    /**
     * Per-OS data directory; holds the sqlite DBs + settings + pdf cache. Data from the old
     * `~/.vgleadsheets` moves there once, here, before anything that injects this opens a file.
     */
    @Provides
    @SingleIn(AppScope::class)
    @Named("workDir")
    fun provideWorkDir(hatchet: Hatchet): File = DataDirMigration(hatchet)
        .resolve(
            old = File(System.getProperty("user.home"), ".vgleadsheets"),
            new = appDataDir(xdgName = "vgleadsheets", nativeName = "VGLeadSheets"),
        )
        .apply { mkdirs() }

    @Provides
    @SingleIn(AppScope::class)
    @Named("CachePath")
    fun provideCachePath(@Named("workDir") workDir: File): String =
        File(workDir, "pdfs").apply { mkdirs() }.absolutePath

    @Provides
    @SingleIn(AppScope::class)
    fun provideHatchet(): Hatchet = JvmHatchet(fallbackTag = "VGLS")

    @Provides
    @SingleIn(AppScope::class)
    fun provideStorage(@Named("workDir") workDir: File): Storage = PropertiesFileStorage(
        file = File(workDir, "settings.properties"),
        header = "VGLeadSheets desktop settings",
    )

    @Provides
    @SingleIn(AppScope::class)
    fun provideAppInfo(): AppInfo = AppInfo(
        isDebug = true,
        versionName = DesktopBuildInfo.VERSION_NAME,
        versionCode = DesktopBuildInfo.VERSION_CODE,
        // The commit's time; null without git, which the menu shows as 0, as before.
        buildTimeMs = DesktopBuildInfo.BUILD_TIME_MS,
        buildBranch = DesktopBuildInfo.BUILD_BRANCH,
    )

    @Provides
    @SingleIn(AppScope::class)
    fun provideTime(): TimeProvider = JavaTimeProvider()

    @Provides
    @SingleIn(AppScope::class)
    fun provideHomeRandomProvider(): RandomProvider = SystemRandomProvider()

    @Provides
    @SingleIn(AppScope::class)
    fun provideHomeSectionOrder(): HomeSectionOrder = ArrivalHomeSectionOrder

    @Provides
    @SingleIn(AppScope::class)
    fun provideStringProvider(): StringProvider = runBlocking { MapStringProvider(loadVglsStrings()) }

    @Provides
    @Named("RunningTest")
    @Suppress("FunctionOnlyReturningConstant")
    fun provideRunningTest(): Boolean = false
}

/**
 * The app-level managers — a straight port of the Android app's AppModule (they construct from
 * Storage / dispatchers / scope, all platform-agnostic).
 */
@BindingContainer
@ContributesTo(AppScope::class)
object JvmAppModule {
    @Provides
    @SingleIn(AppScope::class)
    fun provideShowDebugProvider(
        debugSettingsManager: DebugSettingsManager,
        coroutineScope: CoroutineScope,
        dispatchers: SageDispatchers,
    ): ShowDebugProvider = ShowDebugProvider(debugSettingsManager, coroutineScope, dispatchers)

    @Provides
    @SingleIn(AppScope::class)
    fun provideRenderOverlayProvider(
        debugSettingsManager: DebugSettingsManager,
        coroutineScope: CoroutineScope,
        dispatchers: SageDispatchers,
    ): RenderOverlayProvider = RenderOverlayProvider(debugSettingsManager, coroutineScope, dispatchers)

    @Provides
    @SingleIn(AppScope::class)
    fun provideNotifManager(
        storage: Storage,
        coroutineScope: CoroutineScope,
        hatchet: Hatchet,
    ): NotifManager = createNotifManager(storage, coroutineScope, hatchet)

    @Provides
    @SingleIn(AppScope::class)
    fun provideAppVersionManager(
        storage: Storage,
        updateManager: UpdateManager,
        notifManager: NotifManager,
        actionDeserializer: ActionDeserializer,
        coroutineScope: CoroutineScope,
        dispatchers: SageDispatchers,
        hatchet: Hatchet,
    ): AppVersionManager = AppVersionManager(
        storage,
        updateManager,
        notifManager,
        actionDeserializer,
        coroutineScope,
        dispatchers,
        hatchet,
    )

    @Provides
    @SingleIn(AppScope::class)
    fun provideEnvironmentManager(storage: Storage): EnvironmentManager = EnvironmentManager(
        storage = storage,
        environments = Environment.entries,
        default = Environment.PROD,
    )

    @Provides
    @SingleIn(AppScope::class)
    fun provideGeneralSettingsManager(storage: Storage): GeneralSettingsManager =
        GeneralSettingsManager(storage = storage)

    @Provides
    @SingleIn(AppScope::class)
    fun provideDebugSettingsManager(storage: Storage): DebugSettingsManager = DebugSettingsManager(storage = storage)

    @Provides
    @SingleIn(AppScope::class)
    fun provideSelectedPartManager(storage: Storage): SelectedPartManager = SelectedPartManager(storage = storage)

    @Provides
    @SingleIn(AppScope::class)
    fun provideSheetColorManager(storage: Storage): SheetColorManager = SheetColorManager(storage = storage)

    @Provides
    @SingleIn(AppScope::class)
    fun provideSheetScrollManager(storage: Storage): SheetScrollManager = SheetScrollManager(storage = storage)

    @Provides
    @SingleIn(AppScope::class)
    fun provideThemeManager(storage: Storage): ThemeManager = ThemeManager(storage = storage)

    @Provides
    @SingleIn(AppScope::class)
    fun provideUrlInfoProvider(
        environmentManager: EnvironmentManager,
        partManager: SelectedPartManager,
        debugSettingsManager: DebugSettingsManager,
        coroutineScope: CoroutineScope,
        dispatchers: SageDispatchers,
    ): UrlInfoProvider = UrlInfoProvider(
        environmentManager,
        partManager,
        debugSettingsManager,
        coroutineScope,
        dispatchers,
    )

    @Provides
    @SingleIn(AppScope::class)
    fun provideDelayManager(
        debugSettingsManager: DebugSettingsManager,
        coroutineScope: CoroutineScope,
        dispatchers: SageDispatchers,
    ): DelayManager = DelayManagerImpl(debugSettingsManager, dispatchers, coroutineScope)

    @Provides
    @SingleIn(AppScope::class)
    fun provideEventDispatcher(analytics: Analytics): EventDispatcher = EventDispatcherReal(analytics = analytics)
}
