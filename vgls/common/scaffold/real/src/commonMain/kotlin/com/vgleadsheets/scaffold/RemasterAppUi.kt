package com.vgleadsheets.scaffold

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.transitions.SlideTransition
import net.sigmabeta.sage.ui.voyager.LocalScreenLifecycleOwner
import net.sigmabeta.sage.ui.voyager.WithPerScreenViewModelStore
import com.vgleadsheets.bottombar.NavBarState
import com.vgleadsheets.bottombar.NavBarViewModel
import com.vgleadsheets.nav.NavViewModel
import com.vgleadsheets.nav.RoutedScreen
import com.vgleadsheets.topbar.TopBarViewModel
import dev.zacsweers.metrox.viewmodel.metroViewModel
import net.sigmabeta.sage.appcomm.EventSink
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.list.WidthClass
import net.sigmabeta.sage.ui.composables.ReExpandTopBarOnRouteChange
import net.sigmabeta.sage.ui.composables.rememberTopBarScroll
import net.sigmabeta.sage.ui.composables.topBarNestedScroll
import com.vgleadsheets.nav.Destination
import com.vgleadsheets.ui.theme.AppTheme
import com.vgleadsheets.ui.theme.LocalSheetColorMode

private val HEIGHT_COMPACT = 480.dp

@Suppress("MaxLineLength")
@Composable
fun RemasterAppUi(
    modifier: Modifier
) {
    val snackbarScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val topBarScroll = rememberTopBarScroll()

    val navViewModel = metroViewModel<NavViewModel>()

    // Materialized before the theme so the persisted theme choice picks the color scheme.
    val appUiViewModel: AppUiViewModel = metroViewModel()
    val themeMode by appUiViewModel.themeMode.collectAsState()
    val sheetColorMode by appUiViewModel.sheetColorMode.collectAsState()

    navViewModel.snackbarScope = snackbarScope
    navViewModel.snackbarHostState = snackbarHostState

    // Current route for nav-rail selection — updated from the Voyager navigator's top screen below.
    var currentRoute by remember { mutableStateOf(Destination.HOME.noArgs()) }
    ReExpandTopBarOnRouteChange(topBarScroll, routeKey = currentRoute)

    val topBarViewModel: TopBarViewModel = metroViewModel()
    val topBarVmState by topBarViewModel.uiState.collectAsState()
    val topBarConfig = TopBarConfig(
        state = topBarVmState,
        scroll = topBarScroll,
        handleAction = remember { { action: SageAction -> topBarViewModel.sendAction(action) } },
    )

    val navBarViewModel: NavBarViewModel = metroViewModel()
    val bottomBarVmState by navBarViewModel.uiState.collectAsState()

    // Short windows (e.g. landscape phone) collapse the top bar on scroll to reclaim vertical space.
    val windowInfo = LocalWindowInfo.current
    val heightDp = with(LocalDensity.current) { windowInfo.containerSize.height.toDp() }
    val actualModifier = if (heightDp < HEIGHT_COMPACT) {
        modifier.topBarNestedScroll(topBarScroll)
    } else {
        modifier
    }

    AppTheme(
        darkTheme = themeMode.darkOverride,
    ) {
        CompositionLocalProvider(LocalSheetColorMode provides sheetColorMode) {
            AppContent(
                topBarConfig = topBarConfig,
                navBarState = bottomBarVmState,
                navEventSink = navViewModel,
                currentRoute = currentRoute,
                snackbarHostState = snackbarHostState,
                modifier = actualModifier,
                screen = { innerPadding, widthClass ->
                    VoyagerNavHost(
                        innerPadding = innerPadding,
                        displayWidthClass = widthClass,
                        navViewModel = navViewModel,
                        onRouteChange = { currentRoute = it },
                    )
                },
            )
        }
    }
}

@Composable
fun AppContent(
    topBarConfig: TopBarConfig,
    navBarState: NavBarState,
    navEventSink: EventSink,
    currentRoute: String?,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    modifier: Modifier,
    syntheticWidthClass: WidthClass? = null,
    screen: @Composable (PaddingValues, WidthClass) -> Unit,
) {
    val displayWidthClass = syntheticWidthClass ?: currentWindowWidthClassSynthetic()
    val layoutType = navSuiteTypeFor(displayWidthClass)

    VglsNavSuiteScaffold(
        layoutType = layoutType,
        currentRoute = currentRoute,
        navEventSink = navEventSink,
        topBarConfig = topBarConfig,
        navBarState = navBarState,
        snackbarHostState = snackbarHostState,
        modifier = modifier,
        screen = { innerPadding -> screen(innerPadding, displayWidthClass) },
    )
}

@Composable
private fun VoyagerNavHost(
    innerPadding: PaddingValues,
    displayWidthClass: WidthClass,
    navViewModel: NavViewModel,
    onRouteChange: (String) -> Unit,
) {
    // Voyager owns the back stack now (replacing the AndroidX NavHost). Screens read the width class
    // off LocalDisplayWidthClass since Screen.Content() takes no params. Voyager's own back handling
    // is disabled (onBackPressed = { false }) because each screen's BackHandler already routes
    // DeviceBack -> SageEvent.NavigateBack -> NavViewModel -> navigator.pop().
    CompositionLocalProvider(
        LocalDisplayWidthClass provides displayWidthClass,
        // Screens resume and pause with the host window/activity, so a screen sends Resume only once
        // the host is foregrounded.
        LocalScreenLifecycleOwner provides LocalLifecycleOwner.current,
    ) {
        Navigator(HomeScreen, onBackPressed = { false }) { navigator ->
            navViewModel.navigator = navigator
            navViewModel.screenForRoute = ::screenForRoute

            val topRoute = (navigator.lastItem as? RoutedScreen)?.route
            LaunchedEffect(topRoute) {
                if (topRoute != null) onRouteChange(topRoute)
            }

            SlideTransition(
                navigator = navigator,
                modifier = Modifier.padding(innerPadding).fillMaxSize(),
            ) { screen ->
                // Each screen gets its own ViewModelStore on JVM/desktop (Android passthrough) so
                // metroViewModel<VM>() resolves a fresh VM per screen instead of sharing the Window's.
                WithPerScreenViewModelStore(screen) {
                    screen.Content()
                }
            }
        }
    }
}
