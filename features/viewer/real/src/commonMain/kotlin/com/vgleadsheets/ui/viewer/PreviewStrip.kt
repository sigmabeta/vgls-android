package com.vgleadsheets.ui.viewer

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import com.vgleadsheets.bitmaps.SheetConstants
import com.vgleadsheets.composables.previews.PreviewSheet
import com.vgleadsheets.images.LoadingIndicatorConfig
import net.sigmabeta.sage.images.PdfSize
import net.sigmabeta.sage.ui.pagestrip.PageStripLayout
import net.sigmabeta.sage.ui.pagestrip.TurnDirection
import net.sigmabeta.sage.ui.pagestrip.canTurn
import net.sigmabeta.sage.ui.pagestrip.placePage
import kotlin.math.roundToInt

/**
 * The page strip as previews and screenshots show it, where there is no decoder: placeholder sheets
 * laid out where the strip would place them on opening at [ViewerState.focusedPage], with the Turn
 * buttons the strip would allow there.
 */
@Composable
internal fun PreviewStrip(sheet: ViewerSheet, state: ViewerState, modifier: Modifier) {
    BoxWithConstraints(modifier) {
        val width = constraints.maxWidth.toFloat()
        val height = constraints.maxHeight.toFloat()
        val layout = PageStripLayout(sheet.pageCount, SheetConstants.ASPECT_RATIO, width, height)
        val focused = state.focusedPage.coerceIn(0, sheet.pageCount - 1)
        val position = placePage(layout, focused)
        val pageHeight = (layout.pageWidth / SheetConstants.ASPECT_RATIO).roundToInt()
        val top = ((height - pageHeight) / 2).roundToInt()

        repeat(sheet.pageCount) { page ->
            val left = (layout.pageStart(page) - position.offset).roundToInt()
            if (left + layout.pageWidth >= 0 && left <= width) {
                PreviewSheet(
                    loadingIndicatorConfig = LoadingIndicatorConfig(
                        title = sheet.title,
                        gameName = sheet.gameName,
                        composers = sheet.composers,
                        pageNumber = page,
                        loaderSize = PdfSize.FILL,
                        maxWidth = layout.pageWidth.roundToInt(),
                        maxHeight = pageHeight,
                    ),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset { IntOffset(left, top) },
                )
            }
        }

        if (!state.isZoomedIn) {
            TurnDirection.entries.forEach { direction ->
                TurnButton(
                    direction = direction,
                    canTurn = canTurn(layout, position.offset, focused, direction),
                    visible = state.buttonsVisible,
                    onClick = {},
                )
            }
        }
    }
}
