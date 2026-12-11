package com.vgleadsheets.uitest.harness

import coil3.ImageLoader
import coil3.PlatformContext
import com.vgleadsheets.appcomm.ActionDeserializer
import com.vgleadsheets.downloader.FakeSheetDownloader
import com.vgleadsheets.downloader.SheetDownloader
import com.vgleadsheets.downloader.StorageDirectoryProvider
import com.vgleadsheets.database.dao.SongDataSource
import com.vgleadsheets.environment.Environment
import com.vgleadsheets.network.DisabledVgmMetadataApi
import com.vgleadsheets.network.FakeModelGenerator
import com.vgleadsheets.network.FakeSheetDownloadApi
import com.vgleadsheets.network.FakeVglsApi
import com.vgleadsheets.network.SheetDownloadApi
import com.vgleadsheets.network.VglsApi
import com.vgleadsheets.network.VgmMetadataApi
import com.vgleadsheets.notif.NotifManager
import com.vgleadsheets.notif.createNotifManager
import com.vgleadsheets.offline.OfflineDownloader
import com.vgleadsheets.offline.OfflineWorkScheduler
import com.vgleadsheets.remaster.home.ArrivalHomeSectionOrder
import com.vgleadsheets.remaster.home.HomeSectionOrder
import com.vgleadsheets.remaster.home.RandomProvider
import com.vgleadsheets.remaster.home.SystemRandomProvider
import com.vgleadsheets.repository.OfflineRepository
import com.vgleadsheets.repository.SongRepository
import com.vgleadsheets.repository.UpdateManager
import com.vgleadsheets.settings.display.SheetColorManager
import com.vgleadsheets.settings.display.SheetScrollManager
import com.vgleadsheets.settings.display.ThemeManager
import com.vgleadsheets.settings.part.SelectedPartManager
import com.vgleadsheets.strings.loadVglsStrings
import com.vgleadsheets.urlinfo.UrlInfoProvider
import com.vgleadsheets.versions.AppVersionManager
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Named
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.createGraphFactory
import dev.zacsweers.metrox.viewmodel.ViewModelGraph
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runBlocking
import net.sigmabeta.sage.analytics.Analytics
import net.sigmabeta.sage.appcomm.EventDispatcher
import net.sigmabeta.sage.appinfo.AppInfo
import net.sigmabeta.sage.connectivity.NetworkStatus
import net.sigmabeta.sage.connectivity.NetworkStatusProvider
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.coroutines.appCoroutineScope
import net.sigmabeta.sage.coroutines.bindings.JvmDispatcherBindings
import net.sigmabeta.sage.debug.RenderOverlayProvider
import net.sigmabeta.sage.debug.ShowDebugProvider
import net.sigmabeta.sage.di.AppScope
import net.sigmabeta.sage.events.EventDispatcherReal
import net.sigmabeta.sage.list.DelayManager
import net.sigmabeta.sage.logging.BasicHatchet
import net.sigmabeta.sage.logging.Hatchet
import net.sigmabeta.sage.perf.NoopBackend
import net.sigmabeta.sage.perf.PerfBackend
import net.sigmabeta.sage.perf.PerfMeasurer
import net.sigmabeta.sage.perf.PerfMeasurerImpl
import net.sigmabeta.sage.settings.DebugSettingsManager
import net.sigmabeta.sage.settings.GeneralSettingsManager
import net.sigmabeta.sage.settings.environment.EnvironmentManager
import net.sigmabeta.sage.storage.common.Storage
import net.sigmabeta.sage.testing.FakeStorage
import net.sigmabeta.sage.time.JavaTimeProvider
import net.sigmabeta.sage.time.TimeProvider
import net.sigmabeta.sage.ui.MapStringProvider
import net.sigmabeta.sage.ui.StringProvider
import net.sigmabeta.sage.viewmodel.factory.ViewModelFactoryBindings
import okio.Path.Companion.toOkioPath
import java.io.File
import java.nio.file.Files
import java.util.Random

/**
 * The Metro graph the UI specs host the real shell over. It holds what the apps' own graphs hold, with
 * fakes where those would reach outside the test: [FakeVglsApi] over the seeded [FakeModelGenerator] for
 * the catalogue, fake sheet downloads, an in-memory [Storage], an always-online network, and an
 * [ImageLoader] that draws a flat colour for every request, and a [FlatColourSheetDecoderSource] that opens every
 * Sheet as flat-colour Pages. The databases are the platform's own
 * (`TestDatabases`, one per test tree), in memory.
 *
 * Every `@ContributesIntoMap` ViewModel and `@ContributesTo` module on the test classpath aggregates
 * into it, as into the apps' graphs. One graph per test, so nothing a test does reaches the next.
 */
@SingleIn(AppScope::class)
@DependencyGraph(
    AppScope::class,
    bindingContainers = [JvmDispatcherBindings::class, ViewModelFactoryBindings::class],
)
@Suppress("TooManyFunctions", "LongParameterList")
interface TestAppGraph : ViewModelGraph {
    val hatchet: Hatchet
    val stringProvider: StringProvider
    val imageLoader: ImageLoader
    val sheetDecoderSource: FlatColourSheetDecoderSource

    // What the viewer spec reads and sets directly: the catalogue, the selected part and the event bus.
    val songRepository: SongRepository
    val songDataSource: SongDataSource
    val selectedPartManager: SelectedPartManager
    val urlInfoProvider: UrlInfoProvider
    val eventDispatcher: EventDispatcher

    /** The app-lifetime scope; cancelled when the test ends, so no work outlives its test. */
    val coroutineScope: CoroutineScope

    @Provides
    @SingleIn(AppScope::class)
    fun provideCoroutineScope(dispatchers: SageDispatchers): CoroutineScope = appCoroutineScope(dispatchers)

    @Provides
    @SingleIn(AppScope::class)
    fun provideHatchet(): Hatchet = BasicHatchet()

    @Provides
    @SingleIn(AppScope::class)
    fun provideStorage(): Storage = FakeStorage()

    @Provides
    @SingleIn(AppScope::class)
    fun provideStringProvider(): StringProvider = runBlocking { MapStringProvider(loadVglsStrings()) }

    @Provides
    @SingleIn(AppScope::class)
    fun provideAppInfo(): AppInfo = AppInfo(
        isDebug = true,
        versionName = "uitest",
        versionCode = 1,
        buildTimeMs = 0L,
        buildBranch = "uitest",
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

    // --- Files: a fresh directory per test ---

    @Provides
    @SingleIn(AppScope::class)
    @Named("workDir")
    fun provideWorkDir(): File = Files.createTempDirectory("vgls-uitest").toFile()

    @Provides
    @SingleIn(AppScope::class)
    @Named("CachePath")
    fun provideCachePath(@Named("workDir") workDir: File): String =
        File(workDir, "pdfs").apply { mkdirs() }.absolutePath

    @Provides
    @SingleIn(AppScope::class)
    fun provideStorageDirProvider(@Named("workDir") workDir: File): StorageDirectoryProvider =
        object : StorageDirectoryProvider {
            override fun getStorageDirectory() = File(workDir, "files").apply { mkdirs() }.toOkioPath()
        }

    // --- The fake API: the catalogue the seed generates, and no network ---

    @Provides
    @SingleIn(AppScope::class)
    @Named("RngSeed")
    fun provideSeed(): Long = SEED_RANDOM_NUMBER_GENERATOR

    @Provides
    @SingleIn(AppScope::class)
    fun provideRandom(@Named("RngSeed") seed: Long): Random = Random(seed)

    @Provides
    @SingleIn(AppScope::class)
    fun provideVglsApi(fakeModelGenerator: FakeModelGenerator): VglsApi = FakeVglsApi(fakeModelGenerator)

    @Provides
    @SingleIn(AppScope::class)
    fun provideSheetDownloadApi(): SheetDownloadApi = FakeSheetDownloadApi()

    @Provides
    @SingleIn(AppScope::class)
    fun provideVgmMetadataApi(): VgmMetadataApi = DisabledVgmMetadataApi

    @Provides
    @SingleIn(AppScope::class)
    fun provideSheetDownloader(fake: FakeSheetDownloader): SheetDownloader = fake

    @Provides
    @SingleIn(AppScope::class)
    fun provideNetworkStatusProvider(): NetworkStatusProvider = AlwaysOnlineNetworkStatusProvider

    // --- Images: a flat colour for every request, from neither the network nor a PDF ---

    @Provides
    @SingleIn(AppScope::class)
    fun provideImageLoader(context: PlatformContext): ImageLoader = fakeImageLoader(context)

    @Provides
    @SingleIn(AppScope::class)
    fun provideSheetDecoderSource(
        songRepository: SongRepository,
        urlInfoProvider: UrlInfoProvider,
    ): FlatColourSheetDecoderSource = FlatColourSheetDecoderSource(songRepository, urlInfoProvider)

    // --- What the apps' AppModules bind ---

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
    fun provideNotifManager(storage: Storage, coroutineScope: CoroutineScope, hatchet: Hatchet): NotifManager =
        createNotifManager(storage, coroutineScope, hatchet)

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
    fun provideGeneralSettingsManager(storage: Storage): GeneralSettingsManager = GeneralSettingsManager(storage)

    @Provides
    @SingleIn(AppScope::class)
    fun provideDebugSettingsManager(storage: Storage): DebugSettingsManager = DebugSettingsManager(storage)

    @Provides
    @SingleIn(AppScope::class)
    fun provideSelectedPartManager(storage: Storage): SelectedPartManager = SelectedPartManager(storage)

    @Provides
    @SingleIn(AppScope::class)
    fun provideSheetColorManager(storage: Storage): SheetColorManager = SheetColorManager(storage)

    @Provides
    @SingleIn(AppScope::class)
    fun provideSheetScrollManager(storage: Storage): SheetScrollManager = SheetScrollManager(storage)

    @Provides
    @SingleIn(AppScope::class)
    fun provideThemeManager(storage: Storage): ThemeManager = ThemeManager(storage)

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

    // The apps' manager reads the debug "artificial delay" setting, which a fresh test never turns on.
    @Provides
    @SingleIn(AppScope::class)
    fun provideDelayManager(): DelayManager = NoDelayManager

    @Provides
    @SingleIn(AppScope::class)
    fun provideEventDispatcher(analytics: Analytics): EventDispatcher = EventDispatcherReal(analytics = analytics)

    // --- What the apps' offline and perf modules bind (Home's sections come from its own container) ---

    @Provides
    @SingleIn(AppScope::class)
    fun provideOfflineDownloader(
        offlineRepository: OfflineRepository,
        sheetDownloader: SheetDownloader,
        threeTenTime: TimeProvider,
        hatchet: Hatchet,
        updateManager: UpdateManager,
    ): OfflineDownloader = OfflineDownloader(
        offlineRepo = offlineRepository,
        sheetDownloader = sheetDownloader,
        threeTenTime = threeTenTime,
        hatchet = hatchet,
        updateManager = updateManager,
    )

    @Provides
    @SingleIn(AppScope::class)
    fun provideOfflineWorkScheduler(): OfflineWorkScheduler = NoOfflineWorkScheduler

    @Provides
    @SingleIn(AppScope::class)
    fun providePerfBackend(): PerfBackend = NoopBackend()

    @Provides
    @SingleIn(AppScope::class)
    fun providePerfMeasurer(backend: PerfBackend, dispatchers: SageDispatchers): PerfMeasurer =
        PerfMeasurerImpl(backend, dispatchers)

    @DependencyGraph.Factory
    fun interface Factory {
        fun create(): TestAppGraph
    }

    companion object {
        /** The apps' seed, so the fake catalogue holds the games, songs and composers the specs name. */
        const val SEED_RANDOM_NUMBER_GENERATOR = 12345L
    }
}

/** Builds a fresh [TestAppGraph]: one per test, so seeded state never leaks between cases. */
fun createTestAppGraph(): TestAppGraph = createGraphFactory<TestAppGraph.Factory>().create()

private object AlwaysOnlineNetworkStatusProvider : NetworkStatusProvider {
    private val online = MutableStateFlow(NetworkStatus.ONLINE)
    override val status: StateFlow<NetworkStatus> = online.asStateFlow()
    override suspend fun checkApiAvailability() = Unit
}

private object NoDelayManager : DelayManager {
    override fun shouldDelay() = false
}

private object NoOfflineWorkScheduler : OfflineWorkScheduler {
    override fun scheduleDownload() = Unit
    override fun schedulePeriodicDownload() = Unit
}
