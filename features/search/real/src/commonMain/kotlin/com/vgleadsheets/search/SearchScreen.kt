package com.vgleadsheets.search

import com.vgleadsheets.composables.Dimensions

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import net.sigmabeta.sage.appcomm.ActionSink
import net.sigmabeta.sage.components.ListModel
import net.sigmabeta.sage.ui.composables.Content
import net.sigmabeta.sage.ui.list.LocalListSideInsets
import kotlinx.collections.immutable.ImmutableList

@Composable
@Suppress("LongMethod")
fun SearchScreen(
    query: String,
    results: ImmutableList<ListModel>,
    actionSink: ActionSink,
    textFieldUpdater: (String) -> Unit,
    showDebug: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize(),
    ) {
        val enoughToGetBelowSearchBar: Dp = 96.dp
        val topInsets = WindowInsets.statusBars
        // This grid isn't one of SAGE's list screens, so it adds the scaffold's side insets (cutouts,
        // landscape nav bar) and the nav bar clearance itself, like they do.
        val sideInsets = LocalListSideInsets.current
        val sidePadding = WindowInsets(
            left = Dimensions.marginSide,
            right = Dimensions.marginSide,
        ).add(sideInsets)

        val contentPadding: PaddingValues = WindowInsets(top = enoughToGetBelowSearchBar)
            .add(topInsets)
            .add(sidePadding)
            .add(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
            .asPaddingValues()

        val listState = rememberLazyGridState()
        LaunchedEffect(results) { listState.animateScrollToItem(0) }

        LazyVerticalGrid(
            state = listState,
            contentPadding = contentPadding,
            columns = GridCells.Adaptive(160.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(
                items = results,
                key = { it.dataId },
                contentType = { it.layoutId() },
                span = {
                    if (it.columns < 1) {
                        GridItemSpan(maxLineSpan)
                    } else {
                        GridItemSpan(it.columns)
                    }
                }
            ) {
                it.Content(
                    sink = actionSink,
                    debug = showDebug,
                    mod = Modifier.animateItem(),
                    pad = PaddingValues(),
                )
            }
        }

        val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < DARK_LUMINANCE_THRESHOLD
        val topPaddingForSearchBar = topInsets.asPaddingValues().calculateTopPadding()

        SearchBar(
            text = query,
            textFieldUpdater = textFieldUpdater,
            actionSink = actionSink,
            modifier = Modifier
                .windowInsetsPadding(sideInsets)
                .padding(top = topPaddingForSearchBar + 16.dp),
        )

        // Scrim for android status bar
        Spacer(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(
                    topPaddingForSearchBar
                        .times(2)
                )
                .background(brush = Brush.verticalGradient(colors = scrimColors(isDarkTheme)))
        )
    }
}

// The app's own theme setting decides this, not the system's: judge the scheme actually on screen.
private const val DARK_LUMINANCE_THRESHOLD = 0.5f

@Suppress("MagicNumber")
private fun scrimColors(isDarkTheme: Boolean) = if (isDarkTheme) {
    listOf(
        Color(0, 0, 0, 160),
        Color(0, 0, 0, 64),
        Color(0, 0, 0, 0),
    )
} else {
    listOf(
        Color(255, 255, 255, 255),
        Color(255, 255, 255, 192),
        Color(255, 255, 255, 0),
    )
}
