package com.vgleadsheets.ui.viewer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import com.vgleadsheets.appcomm.VglsAction
import com.vgleadsheets.pdf.LocalSheetDecoderSource
import com.vgleadsheets.strings.VglsStringId
import com.vgleadsheets.ui.theme.LocalSheetColorMode
import kotlinx.coroutines.launch
import net.sigmabeta.sage.appcomm.ActionSink
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.components.ErrorStateListModel
import net.sigmabeta.sage.ui.Icon
import net.sigmabeta.sage.ui.composables.EmptyListIndicator
import net.sigmabeta.sage.ui.composables.LocalSageStringProvider
import net.sigmabeta.sage.ui.composables.text
import net.sigmabeta.sage.ui.list.LocalListSideInsets
import net.sigmabeta.sage.ui.pagestrip.DecoderState
import net.sigmabeta.sage.ui.pagestrip.PageStrip
import net.sigmabeta.sage.ui.pagestrip.PageStripState
import net.sigmabeta.sage.ui.pagestrip.TurnDirection
import net.sigmabeta.sage.ui.pagestrip.decoderOrNull
import net.sigmabeta.sage.ui.pagestrip.rememberDocumentRegionDecoder
import net.sigmabeta.sage.ui.pagestrip.rememberPageStripState
import net.sigmabeta.sage.ui.vector

/**
 * The sheet viewer, the same on Android and desktop: every Page of the Sheet in SAGE's page strip,
 * with the previous/next Turn buttons over it.
 *
 * - The strip pans, zooms, and Turns on the arrow and page keys; in portrait it pages one Page per
 *   swipe unless [ViewerState.scrollFreelyInPortrait] is on, when it scrolls freely. Its Focused page
 *   is recorded in [ViewerState.focusedPage], and it opens on that Page.
 * - Tapping the Sheet shows the app bars. Back and Escape leave the viewer.
 * - The Turn buttons respond to taps only, so a drag that starts on one still scrolls the strip. They
 *   fade on the view-model's timer, look disabled when no Turn is possible that way, and are hidden
 *   while the strip is zoomed.
 * - Under inspection mode (previews and screenshots) there is no decoder, so the Pages are drawn as
 *   placeholder sheets.
 */
@Composable
fun ViewerScreen(
    state: ViewerState,
    actionSink: ActionSink,
    showDebug: Boolean,
    modifier: Modifier,
) {
    val error = state.error(LocalSageStringProvider.current)
    if (error.isNotEmpty()) {
        EmptyListIndicator(
            model = error.first(),
            modifier = modifier,
            showDebug = showDebug,
            onBlack = true,
        )
        return
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .viewerKeys(actionSink),
    ) {
        val sheet = state.sheet() ?: return@Box

        if (LocalInspectionMode.current) {
            PreviewStrip(sheet, state, Modifier.fillMaxSize())
        } else {
            SheetStrip(sheet, state, actionSink, showDebug)
        }

        if (state.shouldShowLyricsWarning()) {
            LyricsWarning()
        }
    }
}

/**
 * The keys the strip leaves to the viewer: Back and Escape leave it, and the Turn keys (which the
 * strip handles itself) restart the button timer.
 */
private fun Modifier.viewerKeys(actionSink: ActionSink) = this
    .onPreviewKeyEvent { event ->
        if (event.type == KeyEventType.KeyDown) {
            when (event.key) {
                Key.DirectionLeft, Key.PageUp -> actionSink.sendAction(Action.LeftArrowPressed)
                Key.DirectionRight, Key.PageDown -> actionSink.sendAction(Action.RightArrowPressed)
            }
        }
        false
    }
    .onKeyEvent { event ->
        val isBack = event.key == Key.Back || event.key == Key.Escape
        if (isBack && event.type == KeyEventType.KeyDown) {
            actionSink.sendAction(SageAction.DeviceBack)
        }
        isBack
    }

@Composable
private fun BoxScope.SheetStrip(
    sheet: ViewerSheet,
    state: ViewerState,
    actionSink: ActionSink,
    showDebug: Boolean,
) {
    // The config doesn't name the part, so a change of part opens the Sheet again.
    val decoder = key(sheet.partApiId) { rememberDocumentRegionDecoder(LocalSheetDecoderSource.current, sheet.config) }
    if (decoder is DecoderState.Failed) {
        EmptyListIndicator(
            model = ErrorStateListModel(
                failedOperationName = OPERATION_OPEN_SHEET,
                errorString = VglsStringId.ERROR_VIEWER_SHEET_NOT_LOADED.text(),
                error = decoder.cause,
            ),
            // Like a Page that failed to load: tapping anywhere opens the Sheet again.
            modifier = Modifier.fillMaxSize().clickable(onClick = decoder.retry),
            showDebug = showDebug,
            onBlack = true,
        )
        return
    }

    val initialPage = state.focusedPage.coerceIn(0, sheet.pageCount - 1)
    val strip = rememberPageStripState(
        initialPage = initialPage,
        onFocusedPageChange = { actionSink.sendAction(Action.FocusedPageChanged(it)) },
    )
    // A link past the Sheet opens on its last Page: the state records the Page actually shown.
    LaunchedEffect(initialPage, state.focusedPage) {
        if (initialPage != state.focusedPage) actionSink.sendAction(Action.FocusedPageChanged(initialPage))
    }
    LaunchedEffect(strip) {
        snapshotFlow { strip.isZoomed }.collect { isZoomed ->
            actionSink.sendAction(if (isZoomed) VglsAction.PageZoomedIn else VglsAction.PageZoomedOutMax)
        }
    }

    val strings = LocalSageStringProvider.current
    val sheetColorMode = LocalSheetColorMode.current
    val opened = decoder.decoderOrNull
    val onPaper = remember(opened, sheetColorMode) { opened?.let { PaperDecoder(it, sheetColorMode) } }
    PageStrip(
        state = strip,
        decoder = onPaper,
        onTap = { actionSink.sendAction(Action.ScreenClicked) },
        modifier = Modifier.fillMaxSize(),
        pageDescription = { page -> sheet.pageDescription(page, strings) },
        snapToPages = !state.scrollFreelyInPortrait,
    )

    TurnButtons(strip, state, actionSink)
}

@Composable
private fun BoxScope.TurnButtons(
    strip: PageStripState,
    state: ViewerState,
    actionSink: ActionSink,
) {
    if (state.isZoomedIn || strip.isZoomed) {
        return
    }
    val scope = rememberCoroutineScope()
    TurnButton(
        direction = TurnDirection.BACKWARD,
        canTurn = strip.canTurnBackward,
        visible = state.buttonsVisible,
        onClick = {
            actionSink.sendAction(Action.PrevButtonClicked)
            scope.launch { strip.turn(TurnDirection.BACKWARD) }
        },
    )
    TurnButton(
        direction = TurnDirection.FORWARD,
        canTurn = strip.canTurnForward,
        visible = state.buttonsVisible,
        onClick = {
            actionSink.sendAction(Action.NextButtonClicked)
            scope.launch { strip.turn(TurnDirection.FORWARD) }
        },
    )
}

@Composable
@Suppress("MagicNumber")
private fun BoxScope.LyricsWarning() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxWidth()
            .align(Alignment.BottomCenter)
            .background(Color(0, 0, 0, 160))
            // The banner is full-bleed; its content isn't.
            .windowInsetsPadding(LocalListSideInsets.current)
            .padding(horizontal = 8.dp),
    ) {
        Icon(
            imageVector = Icon.Warning.vector(),
            tint = Color.White,
            contentDescription = null,
        )

        Text(
            text = VglsStringId.VIEWER_WARNING_NO_LYRICS.text(),
            color = Color.White,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier
                .padding(start = 8.dp)
                .padding(vertical = 32.dp),
        )
    }
}

private const val OPERATION_OPEN_SHEET = "viewer.openSheet"
