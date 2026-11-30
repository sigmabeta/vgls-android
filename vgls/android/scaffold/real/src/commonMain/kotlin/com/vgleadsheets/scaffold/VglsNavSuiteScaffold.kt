package com.vgleadsheets.scaffold

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteColors
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.vgleadsheets.bottombar.NavBarItem
import com.vgleadsheets.bottombar.NavBarState
import com.vgleadsheets.bottombar.NavBarVisibility
import com.vgleadsheets.topbar.RemasterTopBar
import net.sigmabeta.sage.appcomm.EventSink
import net.sigmabeta.sage.appcomm.SageEvent
import net.sigmabeta.sage.ui.composables.text
import net.sigmabeta.sage.ui.list.LocalListSideInsets
import net.sigmabeta.sage.ui.vector

@OptIn(ExperimentalMaterial3Api::class)
@Composable
@Suppress("MaxLineLength")
fun VglsNavSuiteScaffold(
    layoutType: NavigationSuiteType,
    currentRoute: String?,
    navEventSink: EventSink,
    topBarConfig: TopBarConfig,
    navBarState: NavBarState,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
    screen: @Composable (PaddingValues) -> Unit = {},
) {
    val colors: NavigationSuiteColors = NavigationSuiteDefaults.colors()
    val defaultItemColors = NavigationSuiteDefaults.itemColors()

    Row(
        modifier = modifier.fillMaxSize()
    ) {
        val shouldNavBeVisible = navBarState.visibility == NavBarVisibility.VISIBLE
        val shouldNavBeRail = layoutType == NavigationSuiteType.NavigationRail
        val navSuiteItems = navSuiteItems(shouldNavBeRail, currentRoute, navEventSink)
        val navItemProvider by rememberStateOfItems(navSuiteItems)
        val isRailVisible = shouldNavBeVisible && shouldNavBeRail
        val isBottomBarVisible = navBarState.actualVisibility == NavBarVisibility.VISIBLE && !shouldNavBeRail

        AnimatedVisibility(
            visible = isRailVisible,
            label = "NavRailVisibility"
        ) {
            NavigationRail(
                containerColor = colors.navigationRailContainerColor,
                contentColor = colors.navigationRailContentColor,
                // Rail sizes to its own (wrap) width + full height; it must NOT inherit the outer
                // fillMaxSize modifier or it eats the whole Row and hides the content.
                modifier = Modifier,
                // The rail pads only its own sides: start (cutout / nav bar) and vertical. Padding its
                // end side too would leave a gap, since the content beside it handles that edge.
                // Not safeDrawing, so the rail doesn't resize when the keyboard opens.
                windowInsets = WindowInsets.systemBars
                    .union(WindowInsets.displayCutout)
                    .only(WindowInsetsSides.Start + WindowInsetsSides.Vertical),
            ) {
                navItemProvider.itemList.forEach {
                    NavigationRailItem(
                        modifier = it.modifier,
                        selected = it.selected,
                        onClick = it.onClick,
                        icon = { NavigationItemIcon(icon = it.icon, badge = it.badge) },
                        enabled = it.enabled,
                        label = it.label,
                        alwaysShowLabel = it.alwaysShowLabel,
                        colors =
                        it.colors?.navigationRailItemColors
                            ?: defaultItemColors.navigationRailItemColors,
                        interactionSource = it.interactionSource
                    )
                }
            }
        }

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = { RemasterTopBar(state = topBarConfig.state, scrollBehavior = topBarConfig.behavior, handleAction = topBarConfig.handleAction) },
            bottomBar = { RemasterBottomBar(state = navBarState, layoutType = layoutType, navItemProvider = navItemProvider) },
            snackbarHost = {
                // Scaffold stacks the snackbar above the bottom bar, which already clears the nav bar;
                // with no bottom bar there's nothing between the snackbar and the system bars.
                val snackbarSides = if (isBottomBarVisible) {
                    WindowInsetsSides.Horizontal
                } else {
                    WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom
                }
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(snackbarSides)),
                )
            },
            content = { innerPadding ->
                CompositionLocalProvider(LocalListSideInsets provides listSideInsets(isRailVisible)) {
                    screen(innerPadding)
                }
            },
            // Take the width left over next to the rail (or the whole Row when the rail is hidden).
            // Beside the rail, the rail has already padded the start edge: mark that inset consumed so
            // the top bar's own (start + end) default insets don't pad it a second time.
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .then(
                    if (isRailVisible) {
                        Modifier.consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Start))
                    } else {
                        Modifier
                    }
                ),
        )
    }
}

/**
 * Side insets that list content must add itself (lists read raw insets, not consumed ones): both
 * sides normally, but only the end side while a rail already pads the start.
 */
@Composable
internal fun listSideInsets(isRailVisible: Boolean): WindowInsets = WindowInsets.safeDrawing.only(
    if (isRailVisible) WindowInsetsSides.End else WindowInsetsSides.Horizontal
)

@Composable
fun navSuiteItems(
    shouldBeNavRail: Boolean,
    currentRoute: String?,
    navEventSink: EventSink,
): NavigationSuiteScope.() -> Unit = {
    val items = if (shouldBeNavRail) {
        NavBarItem.RAIL_ITEMS
    } else {
        NavBarItem.BOTTOM_BAR_ITEMS
    }

    items.forEach { navItem ->
        item(
            icon = {
                val label = navItem.labelId.text()
                Icon(navItem.icon.vector(), contentDescription = label)
            },
            label = {
                val label = navItem.labelId.text()
                Text(label)
            },
            selected = currentRoute == navItem.route,
            onClick = {
                navEventSink.sendEvent(
                    SageEvent.NavigateSingleTopLevel(navItem.route, "NavBar")
                )
            }
        )
    }
}
