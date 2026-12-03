package com.vgleadsheets.jvm.di

import coil3.ImageLoader
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metrox.viewmodel.ViewModelGraph
import net.sigmabeta.sage.coroutines.bindings.AppScopeBindings
import net.sigmabeta.sage.coroutines.bindings.JvmDispatcherBindings
import net.sigmabeta.sage.di.AppScope
import net.sigmabeta.sage.logging.Hatchet
import net.sigmabeta.sage.pdf.DocumentRegionDecoderSource
import net.sigmabeta.sage.storage.common.Storage
import net.sigmabeta.sage.ui.StringProvider
import net.sigmabeta.sage.ui.desktopwindow.WindowFocus
import net.sigmabeta.sage.viewmodel.factory.ViewModelFactoryBindings

/**
 * JVM/desktop application Metro graph — the analog of the Android VglsAppGraph, minus the Android
 * Context/Application. Owns every AppScope binding (the same @ContributesTo modules on the JVM
 * classpath) and exposes the accessors DesktopMain reads at the Compose root.
 */
@SingleIn(AppScope::class)
@DependencyGraph(
    AppScope::class,
    bindingContainers = [JvmDispatcherBindings::class, AppScopeBindings::class, ViewModelFactoryBindings::class],
)
interface JvmVglsGraph : ViewModelGraph {
    // metroViewModelFactory is inherited from ViewModelGraph (as in the Android VglsAppGraph).
    val hatchet: Hatchet
    val stringProvider: StringProvider

    // Holds the persisted window size.
    val storage: Storage

    // The desktop Coil ImageLoader (PDF sheet pipeline). DesktopMain registers it as the singleton
    // loader so the shared UI's AsyncImage/rememberAsyncImagePainter resolve — the JVM analog of
    // android's ImagesModule side-effecting SingletonImageLoader.setSafe.
    val imageLoader: ImageLoader

    // The viewer's whole-Sheet decoder (PDFBox), provided at the Compose root as LocalSheetDecoderSource.
    val sheetDecoderSource: DocumentRegionDecoderSource

    // Fed by the window via WindowFocus.TrackWindowFocus; gates JvmNetworkStatusProvider's polling.
    val windowFocus: WindowFocus

    @DependencyGraph.Factory
    fun interface Factory {
        fun create(): JvmVglsGraph
    }
}
