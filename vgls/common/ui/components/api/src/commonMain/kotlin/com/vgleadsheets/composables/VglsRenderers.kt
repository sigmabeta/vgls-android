package com.vgleadsheets.composables

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.vgleadsheets.composables.subs.PdfThumbnail
import net.sigmabeta.sage.components.SectionHeaderListModel
import net.sigmabeta.sage.components.SheetPageCardListModel
import net.sigmabeta.sage.components.SheetPageListModel
import net.sigmabeta.sage.components.SinglePageListModel
import net.sigmabeta.sage.images.SourceInfo
import net.sigmabeta.sage.images.coil.BitmapGenerator
import net.sigmabeta.sage.pdf.PdfConfigById
import net.sigmabeta.sage.ui.StringProvider
import net.sigmabeta.sage.ui.composables.ListModelContent
import net.sigmabeta.sage.ui.composables.ProvideSageRenderers
import net.sigmabeta.sage.ui.composables.SageImageContent
import net.sigmabeta.sage.ui.composables.SageRendererStyle
import net.sigmabeta.sage.ui.composables.SageRenderers

private val sectionHeaderContent: ListModelContent = { model, _, _, modifier, padding ->
    SectionHeader(
        name = (model as SectionHeaderListModel).title,
        modifier = modifier,
        padding = padding,
    )
}

private val sheetPageCardContent: ListModelContent = { model, sink, debug, modifier, padding ->
    SheetPageCard(
        model = (model as SheetPageCardListModel).sheetPageModel,
        actionSink = sink,
        showDebug = debug,
        modifier = modifier,
        padding = padding,
    )
}

private val sheetPageContent: ListModelContent = { model, sink, debug, modifier, padding ->
    SheetPageItem(
        model = model as SheetPageListModel,
        actionSink = sink,
        showDebug = debug,
        modifier = modifier,
        padding = padding,
    )
}

private val singlePageContent: ListModelContent = { model, sink, debug, modifier, padding ->
    SinglePageCard(
        model = model as SinglePageListModel,
        actionSink = sink,
        showDebug = debug,
        modifier = modifier,
        padding = padding,
    )
}

private val pdfImageContent: SageImageContent = { sourceInfo, placeholder, description, modifier ->
    PdfThumbnail(sourceInfo, placeholder, description, modifier)
}

private val previewImageContent: @Composable (SourceInfo, Modifier) -> Unit = { sourceInfo, modifier ->
    Image(
        painter = BitmapPainter(
            image = BitmapGenerator.generateBitmap(previewSeed(sourceInfo.info)),
            filterQuality = FilterQuality.None,
        ),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier,
    )
}

// Spells out the old `songId=` data-class string so the field rename keeps screenshot goldens stable.
private fun previewSeed(info: Any?): String = if (info is PdfConfigById) {
    with(info) {
        "PdfConfigById(songId=$documentId, pageNumber=$pageNumber, isAltSelected=$isAltSelected, " +
            "pdfSize=$pdfSize, maxWidth=$maxWidth, maxHeight=$maxHeight, cacheVersion=$cacheVersion)"
    }
} else {
    info.toString()
}

private val HERO_MAX_HEIGHT = 384.dp

/** VGLS's additions to SAGE's renderer suite: bordered section headers, the sheet rows, PDF images and preview art. */
val VglsRenderers = SageRenderers(
    style = SageRendererStyle(heroMaxHeight = HERO_MAX_HEIGHT),
    contentFor = { model ->
        when (model) {
            is SectionHeaderListModel -> sectionHeaderContent
            is SheetPageCardListModel -> sheetPageCardContent
            is SheetPageListModel -> sheetPageContent
            is SinglePageListModel -> singlePageContent
            else -> null
        }
    },
    previewImage = previewImageContent,
    imageContentFor = { sourceInfo ->
        if (sourceInfo.info is PdfConfigById) pdfImageContent else null
    },
)

/** Installs [VglsRenderers] and [stringProvider] for everything in [content]. */
@Composable
fun ProvideVglsRenderers(
    stringProvider: StringProvider,
    content: @Composable () -> Unit,
) {
    ProvideSageRenderers(stringProvider, VglsRenderers, content)
}
