package com.vgleadsheets.di.images

import com.vgleadsheets.downloader.SheetDownloader
import com.vgleadsheets.pdf.VglsPdfRegionTrace
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.di.AppScope
import net.sigmabeta.sage.pdf.DocumentRegionDecoderSource
import net.sigmabeta.sage.pdf.PdfRendererDocumentRegionDecoderFactory

/** The viewer's whole-Sheet decoder: SAGE's PdfRenderer decoder over the downloaded Sheet. */
@BindingContainer
@ContributesTo(AppScope::class)
object PdfModule {
    @Provides
    @SingleIn(AppScope::class)
    fun provideSheetDecoderSource(
        sheetDownloader: SheetDownloader,
        sageDispatchers: SageDispatchers,
    ): DocumentRegionDecoderSource = PdfRendererDocumentRegionDecoderFactory(
        fileSource = sheetDownloader,
        dispatcher = sageDispatchers.computation,
        trace = VglsPdfRegionTrace,
    )
}
