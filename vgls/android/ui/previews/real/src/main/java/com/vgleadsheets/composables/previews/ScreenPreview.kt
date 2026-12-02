package com.vgleadsheets.composables.previews

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import com.vgleadsheets.bottombar.NavBarState
import com.vgleadsheets.bottombar.NavBarVisibility
import com.vgleadsheets.composables.Dimensions
import com.vgleadsheets.composables.ProvideVglsRenderers
import com.vgleadsheets.scaffold.AppContent
import com.vgleadsheets.scaffold.TopBarConfig
import com.vgleadsheets.strings.rememberVglsStringProvider
import com.vgleadsheets.topbar.TopBarState
import com.vgleadsheets.topbar.TopBarVisibility
import com.vgleadsheets.ui.theme.AppTheme
import net.sigmabeta.sage.components.TitleBarModel
import net.sigmabeta.sage.list.ListState
import net.sigmabeta.sage.list.WidthClass
import net.sigmabeta.sage.logging.BasicHatchet
import net.sigmabeta.sage.testing.screenshot.ChromePadding
import net.sigmabeta.sage.testing.screenshot.PreviewChrome
import net.sigmabeta.sage.testing.screenshot.PreviewTheme
import net.sigmabeta.sage.ui.StringProvider
import net.sigmabeta.sage.ui.composables.rememberTopBarScroll
import net.sigmabeta.sage.ui.composables.topBarNestedScroll
import net.sigmabeta.sage.ui.perf.LocalLogger
import net.sigmabeta.sage.testing.screenshot.ListScreenPreview as SageListScreenPreview
import net.sigmabeta.sage.testing.screenshot.ScreenPreview as SageScreenPreview

/**
 * A list screen as the app's navigation entry would show it: VGLS's theme, renderers and app shell
 * around SAGE's list preview.
 */
@Composable
internal fun ListScreenPreview(
    screenState: ListState,
    darkTheme: Boolean,
    syntheticWidthClass: WidthClass,
    topBarVisibility: TopBarVisibility = TopBarVisibility.VISIBLE,
    navBarVisibility: NavBarVisibility = NavBarVisibility.VISIBLE,
) {
    val stringProvider = rememberVglsStringProvider()

    SageListScreenPreview(
        screenState = screenState,
        stringProvider = stringProvider,
        syntheticWidthClass = syntheticWidthClass,
        theme = vglsTheme(darkTheme, stringProvider),
        chrome = vglsChrome(topBarVisibility, navBarVisibility),
        sideMargin = Dimensions.marginSide,
        chromePadding = ChromePadding.OnList,
    )
}

/** A screen that draws its own rows, inside the same theme and shell as [ListScreenPreview]. */
@Composable
internal fun ScreenPreview(
    darkTheme: Boolean,
    topBarVisibility: TopBarVisibility = TopBarVisibility.VISIBLE,
    navBarVisibility: NavBarVisibility = NavBarVisibility.VISIBLE,
    syntheticWidthClass: WidthClass,
    content: @Composable (StringProvider) -> Unit,
) {
    val stringProvider = rememberVglsStringProvider()

    SageScreenPreview(
        stringProvider = stringProvider,
        theme = vglsTheme(darkTheme, stringProvider),
        syntheticWidthClass = syntheticWidthClass,
        chrome = vglsChrome(topBarVisibility, navBarVisibility),
        fillScreen = false,
        content = content,
    )
}

private fun vglsTheme(darkTheme: Boolean, stringProvider: StringProvider): PreviewTheme = { content ->
    AppTheme(darkTheme = darkTheme) {
        CompositionLocalProvider(LocalLogger provides BasicHatchet()) {
            ProvideVglsRenderers(stringProvider, content)
        }
    }
}

/**
 * Roughly equivalent to RemasterAppUi
 */
private fun vglsChrome(
    topBarVisibility: TopBarVisibility,
    navBarVisibility: NavBarVisibility,
): PreviewChrome = { title: TitleBarModel, syntheticWidthClass: WidthClass, content ->
    val topBarScroll = rememberTopBarScroll()
    val topBarConfig = TopBarConfig(
        state = TopBarState(
            model = title,
            visibility = topBarVisibility,
        ),
        scroll = topBarScroll,
        handleAction = { },
    )

    AppContent(
        topBarConfig = topBarConfig,
        navBarState = NavBarState(visibility = navBarVisibility),
        navEventSink = { },
        currentRoute = "",
        modifier = Modifier.topBarNestedScroll(topBarScroll),
        syntheticWidthClass = syntheticWidthClass,
        screen = { innerPadding: PaddingValues, widthClass: WidthClass -> content(innerPadding, widthClass) },
    )
}
