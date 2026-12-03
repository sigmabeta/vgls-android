package com.vgleadsheets.uitest.harness

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import com.vgleadsheets.downloader.sheetPartApiId
import com.vgleadsheets.repository.SongRepository
import com.vgleadsheets.urlinfo.UrlInfoProvider
import com.vgleadsheets.urlinfo.requirePartId
import kotlinx.coroutines.flow.first
import net.sigmabeta.sage.pdf.DocumentRegionDecoder
import net.sigmabeta.sage.pdf.DocumentRegionDecoderSource
import net.sigmabeta.sage.pdf.PdfConfigById
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

/**
 * Opens every Sheet as flat-colour Pages, with the page count the song has for the selected part
 * (Part C when the song has no sheet for that part), so the viewer never reads or renders a PDF.
 */
class FlatColourSheetDecoderSource(
    private val songRepository: SongRepository,
    private val urlInfoProvider: UrlInfoProvider,
) : DocumentRegionDecoderSource {
    private val opensToFail = AtomicInteger(0)

    /** Makes the next [count] opens throw, as a download that fails would, before opening normally again. */
    fun failNextOpens(count: Int) = opensToFail.set(count)

    override suspend fun open(config: PdfConfigById): DocumentRegionDecoder {
        if (opensToFail.getAndUpdate { maxOf(0, it - 1) } > 0) throw IOException("No network.")
        val song = songRepository.getSong(config.documentId).first()
        val part = song.sheetPartApiId(urlInfoProvider.urlInfoFlow.value.requirePartId())
        return FlatColourDecoder(song.pageCount(part, config.isAltSelected).coerceAtLeast(1))
    }
}

/** [pageCount] Pages in the lead sheets' shape, each region decoded as one flat colour. */
private class FlatColourDecoder(override val pageCount: Int) : DocumentRegionDecoder {
    override val pageAspectRatio: Float = PAGE_WIDTH / PAGE_HEIGHT.toFloat()

    override val imageSize = IntSize(pageCount * PAGE_WIDTH, PAGE_HEIGHT)

    override suspend fun decodeRegion(region: IntRect, sampleSize: Int): ImageBitmap {
        val bitmap = ImageBitmap(maxOf(1, region.width / sampleSize), maxOf(1, region.height / sampleSize))
        Canvas(bitmap).drawRect(
            Rect(0f, 0f, bitmap.width.toFloat(), bitmap.height.toFloat()),
            Paint().apply { color = Color.LightGray },
        )
        return bitmap
    }

    override fun close() = Unit

    private companion object {
        /** US Letter at 4 px per point, the shape of a lead sheet. */
        const val PAGE_WIDTH = 2448
        const val PAGE_HEIGHT = 3168
    }
}
