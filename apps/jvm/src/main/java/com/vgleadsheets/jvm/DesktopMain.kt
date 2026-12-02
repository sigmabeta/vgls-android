package com.vgleadsheets.jvm

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import coil3.SingletonImageLoader
import com.vgleadsheets.jvm.di.JvmVglsGraph
import com.vgleadsheets.nav.ActivityEvent
import com.vgleadsheets.nav.NavViewModel
import com.vgleadsheets.scaffold.RemasterAppUi
import com.vgleadsheets.composables.ProvideVglsRenderers
import com.vgleadsheets.strings.VglsStringId
import dev.zacsweers.metrox.viewmodel.LocalMetroViewModelFactory
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.coroutines.flow.consumeAsFlow
import net.sigmabeta.sage.ui.perf.LocalLogger
import net.sigmabeta.sage.ui.desktopwindow.OpenUrlResult
import net.sigmabeta.sage.ui.desktopwindow.openUrl
import net.sigmabeta.sage.ui.desktopwindow.rememberPersistedWindowState

/**
 * Compose Multiplatform entry point for the desktop target. Calls the same [RemasterAppUi] the
 * Android `RemasteredActivity` does — the dividend of Phase 6 (the whole shell is commonMain). The
 * activity's Intent-based nav-event handling (URL open / finish) becomes SAGE's [openUrl] /
 * `exitApplication` here. Sheet rendering is wired via the graph's Coil [ImageLoader] (PDFBox-backed
 * decoder), registered as the process singleton before the first composition.
 */
fun runDesktop(graph: JvmVglsGraph, args: Array<String> = emptyArray()) = application {
    // Mirror android's ImagesModule: make the graph's PDF ImageLoader the singleton the shared UI's
    // AsyncImage/rememberAsyncImagePainter pick up. Set before any sheet composes.
    SingletonImageLoader.setSafe { graph.imageLoader }
    Window(
        onCloseRequest = ::exitApplication,
        state = rememberPersistedWindowState(storage = graph.storage, defaultSize = DEFAULT_WINDOW_SIZE),
        // Source the OS window title from the single string source (app_name), same as Android's
        // manifest android:label — not a hand-typed literal that can drift out of sync.
        title = graph.stringProvider.getString(VglsStringId.APP_NAME),
    ) {
        val windowFocused = LocalWindowInfo.current.isWindowFocused
        LaunchedEffect(windowFocused) { graph.windowFocus.setFocused(windowFocused) }

        // AppTheme is applied inside RemasterAppUi so the persisted theme choice (read from the
        // shell's AppUiViewModel) picks the color scheme.
        //
        // The Compose Window has no ViewModelStoreOwner; provide one at the root so the shell's
        // chrome VMs (NavViewModel/TopBar/NavBar via metroViewModel) resolve. Per-screen stores
        // are handled inside RemasterAppUi (WithPerScreenViewModelStore from :common:ui:voyager).
        val rootStoreOwner = remember {
            object : ViewModelStoreOwner {
                override val viewModelStore = ViewModelStore()
            }
        }
        CompositionLocalProvider(
            LocalMetroViewModelFactory provides graph.metroViewModelFactory,
            LocalViewModelStoreOwner provides rootStoreOwner,
        ) {
            ProvideVglsRenderers(graph.stringProvider) {
            CompositionLocalProvider(LocalLogger provides graph.hatchet) {
                val navViewModel = metroViewModel<NavViewModel>()
                LaunchedEffect(navViewModel) {
                    navViewModel.activityEvents.consumeAsFlow().collect { event ->
                        when (event) {
                            ActivityEvent.Finish -> exitApplication()
                            is ActivityEvent.LaunchUrl -> launchUrl(event.url, graph)
                            ActivityEvent.Restart -> Unit
                        }
                    }
                }
                // A link given on the command line opens over Home; the VM holds it until the
                // navigator attaches. Invalid or absent: the app opens normally.
                LaunchedEffect(navViewModel) {
                    openLaunchLink(
                        args = args,
                        openLink = navViewModel::openLink,
                        onInvalid = { graph.hatchet.w("Ignoring invalid link: $it") },
                    )
                }
                RemasterAppUi(modifier = Modifier.fillMaxSize())
            }
            }
        }
    }
}

private val DEFAULT_WINDOW_SIZE = DpSize(800.dp, 600.dp)

private fun launchUrl(url: String, graph: JvmVglsGraph) {
    val result = openUrl(url)
    if (result !is OpenUrlResult.Opened) graph.hatchet.w("Did not open $url: $result")
}
